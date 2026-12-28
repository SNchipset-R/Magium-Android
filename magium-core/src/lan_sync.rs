//! Zero-dependency Local Wi-Fi Cross-Save server & client (HTTP + UDP LAN discovery).
//! Works seamlessly between iPad, Android, Linux, and Windows on the same Wi-Fi —
//! including a built-in web UI at `http://<ip>:<port>` so ANY browser/device can transfer saves!

use serde::{Deserialize, Serialize};
use std::io::{Read, Write};
use std::net::{SocketAddr, TcpListener, TcpStream, UdpSocket};
use std::sync::{
    atomic::{AtomicBool, Ordering},
    Arc, Mutex,
};
use std::thread;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

pub const DEFAULT_SYNC_PORT: u16 = 19472;
pub const DISCOVERY_PORT: u16 = 19473;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct LanSyncStatus {
    pub running: bool,
    pub ip: String,
    pub port: u16,
    pub pin: String,
    pub url: String,
    pub device_name: String,
    pub last_event: String,
    pub received_payload_pending: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DiscoveredPeer {
    pub device_name: String,
    pub ip: String,
    pub port: u16,
}

pub struct LanSyncHandle {
    stop_flag: Arc<AtomicBool>,
    ip: String,
    port: u16,
    pin: String,
    device_name: String,
    export_payload: Arc<Mutex<String>>,
    received_payload: Arc<Mutex<Option<String>>>,
    last_event: Arc<Mutex<String>>,
}

impl LanSyncHandle {
    pub fn start(device_name: String, current_export_payload: String) -> Result<Self, String> {
        let listener = TcpListener::bind(("0.0.0.0", DEFAULT_SYNC_PORT))
            .or_else(|_| TcpListener::bind(("0.0.0.0", 0)))
            .map_err(|e| format!("Could not start Wi-Fi sync server: {e}"))?;
        let port = listener
            .local_addr()
            .map_err(|e| format!("local_addr: {e}"))?
            .port();
        listener
            .set_nonblocking(true)
            .map_err(|e| format!("nonblocking: {e}"))?;

        let ip = detect_local_ipv4().unwrap_or_else(|| "127.0.0.1".to_string());
        let nanos = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|d| d.subsec_nanos())
            .unwrap_or(4829);
        let pin = format!("{:04}", 1000 + (nanos % 9000));

        let stop_flag = Arc::new(AtomicBool::new(false));
        let export_payload = Arc::new(Mutex::new(current_export_payload));
        let received_payload: Arc<Mutex<Option<String>>> = Arc::new(Mutex::new(None));
        let last_event = Arc::new(Mutex::new("Waiting for device on Wi-Fi...".to_string()));

        // Spawn HTTP server thread
        {
            let stop = stop_flag.clone();
            let pin_c = pin.clone();
            let dev_c = device_name.clone();
            let exp = export_payload.clone();
            let rec = received_payload.clone();
            let evt = last_event.clone();
            thread::spawn(move || {
                while !stop.load(Ordering::Relaxed) {
                    match listener.accept() {
                        Ok((stream, peer)) => {
                            let pin_i = pin_c.clone();
                            let dev_i = dev_c.clone();
                            let exp_i = exp.clone();
                            let rec_i = rec.clone();
                            let evt_i = evt.clone();
                            thread::spawn(move || {
                                handle_http_client(stream, peer, &pin_i, &dev_i, &exp_i, &rec_i, &evt_i);
                            });
                        }
                        Err(ref e) if e.kind() == std::io::ErrorKind::WouldBlock => {
                            thread::sleep(Duration::from_millis(40));
                        }
                        Err(_) => {
                            thread::sleep(Duration::from_millis(80));
                        }
                    }
                }
            });
        }

        // Spawn UDP LAN discovery beacon thread so nearby Magium devices auto-find this host
        {
            let stop = stop_flag.clone();
            let msg = format!("MAGIUM_SYNC|{}|{}|{}", device_name.replace('|', " "), ip, port);
            thread::spawn(move || {
                if let Ok(sock) = UdpSocket::bind("0.0.0.0:0") {
                    let _ = sock.set_broadcast(true);
                    let target = SocketAddr::from(([255, 255, 255, 255], DISCOVERY_PORT));
                    while !stop.load(Ordering::Relaxed) {
                        let _ = sock.send_to(msg.as_bytes(), target);
                        for _ in 0..12 {
                            if stop.load(Ordering::Relaxed) {
                                break;
                            }
                            thread::sleep(Duration::from_millis(100));
                        }
                    }
                }
            });
        }

        Ok(Self {
            stop_flag,
            ip,
            port,
            pin,
            device_name,
            export_payload,
            received_payload,
            last_event,
        })
    }

    pub fn update_export_payload(&self, payload: String) {
        if let Ok(mut guard) = self.export_payload.lock() {
            *guard = payload;
        }
    }

    pub fn take_received_payload(&self) -> Option<String> {
        self.received_payload.lock().ok().and_then(|mut g| g.take())
    }

    pub fn status(&self) -> LanSyncStatus {
        let pending = self
            .received_payload
            .lock()
            .map(|g| g.is_some())
            .unwrap_or(false);
        let last_event = self
            .last_event
            .lock()
            .map(|g| g.clone())
            .unwrap_or_default();
        LanSyncStatus {
            running: !self.stop_flag.load(Ordering::Relaxed),
            ip: self.ip.clone(),
            port: self.port,
            pin: self.pin.clone(),
            url: format!("http://{}:{}", self.ip, self.port),
            device_name: self.device_name.clone(),
            last_event,
            received_payload_pending: pending,
        }
    }

    pub fn stop(&self) {
        self.stop_flag.store(true, Ordering::Relaxed);
    }
}

impl Drop for LanSyncHandle {
    fn drop(&mut self) {
        self.stop();
    }
}

pub fn detect_local_ipv4() -> Option<String> {
    let sock = UdpSocket::bind("0.0.0.0:0").ok()?;
    sock.connect("8.8.8.8:80").ok()?;
    let addr = sock.local_addr().ok()?;
    Some(addr.ip().to_string())
}

/// Listen briefly on UDP port 19473 for nearby Magium Wi-Fi Sync hosts.
pub fn discover_lan_peers(timeout_ms: u64) -> Vec<DiscoveredPeer> {
    let mut peers: Vec<DiscoveredPeer> = Vec::new();
    let Ok(sock) = UdpSocket::bind(("0.0.0.0", DISCOVERY_PORT)) else {
        return peers;
    };
    let _ = sock.set_read_timeout(Some(Duration::from_millis(120)));
    let deadline = std::time::Instant::now() + Duration::from_millis(timeout_ms.clamp(250, 3000));
    let mut buf = [0u8; 512];
    while std::time::Instant::now() < deadline {
        if let Ok((n, _src)) = sock.recv_from(&mut buf) {
            if let Ok(line) = std::str::from_utf8(&buf[..n]) {
                let parts: Vec<&str> = line.trim().split('|').collect();
                if parts.len() == 4 && parts[0] == "MAGIUM_SYNC" {
                    if let Ok(port) = parts[3].parse::<u16>() {
                        let ip = parts[2].to_string();
                        if !peers.iter().any(|p| p.ip == ip && p.port == port) {
                            peers.push(DiscoveredPeer {
                                device_name: parts[1].to_string(),
                                ip,
                                port,
                            });
                        }
                    }
                }
            }
        }
    }
    peers
}

/// Pull a full Magium save bundle from a remote device running Wi-Fi Sync.
pub fn pull_save_from_peer(host: &str, port: u16, pin: &str) -> Result<String, String> {
    let addr = format!("{}:{}", host.trim(), port);
    let mut stream = TcpStream::connect_timeout(
        &addr.parse().map_err(|_| format!("Invalid IP address: {addr}"))?,
        Duration::from_secs(5),
    )
    .map_err(|e| format!("Could not reach {addr}: {e}"))?;
    let _ = stream.set_read_timeout(Some(Duration::from_secs(8)));
    let _ = stream.set_write_timeout(Some(Duration::from_secs(5)));

    let req = format!(
        "GET /api/export?pin={} HTTP/1.1\r\nHost: {}\r\nConnection: close\r\n\r\n",
        pin.trim(),
        addr
    );
    stream
        .write_all(req.as_bytes())
        .map_err(|e| format!("Write error: {e}"))?;

    let mut resp = Vec::new();
    stream
        .read_to_end(&mut resp)
        .map_err(|e| format!("Read error: {e}"))?;
    let (status, body) = parse_http_response(&resp)?;
    if status == 403 {
        return Err("Wrong PIN — check the 4-digit PIN on the other device.".to_string());
    }
    if status != 200 {
        return Err(format!("Remote device returned HTTP {status}: {body}"));
    }
    if body.trim().is_empty() {
        return Err("Remote device returned an empty save payload.".to_string());
    }
    Ok(body)
}

/// Push a full Magium save bundle to a remote device running Wi-Fi Sync.
pub fn push_save_to_peer(host: &str, port: u16, pin: &str, payload: &str) -> Result<String, String> {
    let addr = format!("{}:{}", host.trim(), port);
    let mut stream = TcpStream::connect_timeout(
        &addr.parse().map_err(|_| format!("Invalid IP address: {addr}"))?,
        Duration::from_secs(5),
    )
    .map_err(|e| format!("Could not reach {addr}: {e}"))?;
    let _ = stream.set_read_timeout(Some(Duration::from_secs(8)));
    let _ = stream.set_write_timeout(Some(Duration::from_secs(8)));

    let body_bytes = payload.as_bytes();
    let req = format!(
        "POST /api/import?pin={} HTTP/1.1\r\nHost: {}\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n",
        pin.trim(),
        addr,
        body_bytes.len()
    );
    stream
        .write_all(req.as_bytes())
        .and_then(|_| stream.write_all(body_bytes))
        .map_err(|e| format!("Send error: {e}"))?;

    let mut resp = Vec::new();
    stream
        .read_to_end(&mut resp)
        .map_err(|e| format!("Read error: {e}"))?;
    let (status, body) = parse_http_response(&resp)?;
    if status == 403 {
        return Err("Wrong PIN — check the 4-digit PIN on the other device.".to_string());
    }
    if status != 200 {
        return Err(format!("Remote device rejected save (HTTP {status}): {body}"));
    }
    Ok("Saves sent successfully over Wi-Fi!".to_string())
}

fn parse_http_response(raw: &[u8]) -> Result<(u16, String), String> {
    let sep = raw
        .windows(4)
        .position(|w| w == b"\r\n\r\n")
        .ok_or_else(|| "Malformed HTTP response".to_string())?;
    let header_str = String::from_utf8_lossy(&raw[..sep]);
    let status = header_str
        .lines()
        .next()
        .and_then(|l| l.split_whitespace().nth(1))
        .and_then(|s| s.parse::<u16>().ok())
        .unwrap_or(500);
    let body = String::from_utf8_lossy(&raw[sep + 4..]).to_string();
    Ok((status, body))
}

fn handle_http_client(
    mut stream: TcpStream,
    peer: SocketAddr,
    pin: &str,
    device_name: &str,
    export_payload: &Arc<Mutex<String>>,
    received_payload: &Arc<Mutex<Option<String>>>,
    last_event: &Arc<Mutex<String>>,
) {
    let _ = stream.set_read_timeout(Some(Duration::from_secs(6)));
    let _ = stream.set_write_timeout(Some(Duration::from_secs(6)));

    let mut raw = Vec::with_capacity(4096);
    let mut chunk = [0u8; 4096];
    let mut header_end: Option<usize> = None;
    let mut content_len: usize = 0;

    loop {
        match stream.read(&mut chunk) {
            Ok(0) => break,
            Ok(n) => {
                raw.extend_from_slice(&chunk[..n]);
                if header_end.is_none() {
                    if let Some(pos) = raw.windows(4).position(|w| w == b"\r\n\r\n") {
                        header_end = Some(pos + 4);
                        let hdr = String::from_utf8_lossy(&raw[..pos]);
                        for line in hdr.lines() {
                            if let Some((k, v)) = line.split_once(':') {
                                if k.eq_ignore_ascii_case("content-length") {
                                    content_len = v.trim().parse().unwrap_or(0);
                                }
                            }
                        }
                    }
                }
                if let Some(he) = header_end {
                    if raw.len() >= he + content_len {
                        break;
                    }
                }
                if raw.len() > 8 * 1024 * 1024 {
                    break;
                }
            }
            Err(_) => break,
        }
    }

    let Some(he) = header_end else { return };
    let hdr = String::from_utf8_lossy(&raw[..he - 4]).to_string();
    let req_line = hdr.lines().next().unwrap_or("");
    let mut parts = req_line.split_whitespace();
    let method = parts.next().unwrap_or("GET");
    let target = parts.next().unwrap_or("/");
    let body = String::from_utf8_lossy(&raw[he..(he + content_len).min(raw.len())]).to_string();

    let (path, query) = target.split_once('?').unwrap_or((target, ""));
    let query_pin = query
        .split('&')
        .find_map(|kv| kv.strip_prefix("pin="))
        .unwrap_or("");

    match (method, path) {
        ("GET", "/") => {
            let html = build_sync_web_ui(device_name);
            write_http(&mut stream, 200, "text/html; charset=utf-8", &html);
        }
        ("GET", "/api/export") => {
            if query_pin != pin {
                write_http(&mut stream, 403, "text/plain; charset=utf-8", "Invalid PIN");
                return;
            }
            let data = export_payload.lock().map(|g| g.clone()).unwrap_or_default();
            if let Ok(mut e) = last_event.lock() {
                *e = format!("Sent saves to {}", peer.ip());
            }
            write_http(&mut stream, 200, "text/plain; charset=utf-8", &data);
        }
        ("POST", "/api/import") => {
            if query_pin != pin {
                write_http(&mut stream, 403, "text/plain; charset=utf-8", "Invalid PIN");
                return;
            }
            if body.trim().is_empty() {
                write_http(&mut stream, 400, "text/plain; charset=utf-8", "Empty payload");
                return;
            }
            if let Ok(mut g) = received_payload.lock() {
                *g = Some(body.trim().to_string());
            }
            if let Ok(mut e) = last_event.lock() {
                *e = format!("Received saves from {}!", peer.ip());
            }
            write_http(&mut stream, 200, "text/plain; charset=utf-8", "OK");
        }
        _ => {
            write_http(&mut stream, 404, "text/plain; charset=utf-8", "Not found");
        }
    }
}

fn write_http(stream: &mut TcpStream, status: u16, content_type: &str, body: &str) {
    let reason = match status {
        200 => "OK",
        400 => "Bad Request",
        403 => "Forbidden",
        404 => "Not Found",
        _ => "Error",
    };
    let resp = format!(
        "HTTP/1.1 {status} {reason}\r\nContent-Type: {content_type}\r\nContent-Length: {}\r\nAccess-Control-Allow-Origin: *\r\nConnection: close\r\n\r\n{}",
        body.len(),
        body
    );
    let _ = stream.write_all(resp.as_bytes());
}

fn build_sync_web_ui(device_name: &str) -> String {
    format!(
        r#"<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Magium Wi-Fi Cross-Save</title>
<style>
body{{margin:0;padding:24px;font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif;background:#0c0e14;color:#f0e9da;display:flex;justify-content:center}}
.card{{max-width:520px;width:100%;background:#151822;border:1px solid #2b3144;border-radius:18px;padding:24px;box-shadow:0 12px 36px rgba(0,0,0,.45)}}
h1{{margin:0 0 6px;color:#e2b45a;font-size:24px}} p{{color:#a7a094;font-size:14px;line-height:1.5}}
input,textarea{{width:100%;box-sizing:border-box;background:#0c0e14;color:#f0e9da;border:1px solid #2b3144;border-radius:12px;padding:12px;font-size:15px;margin:8px 0 14px}}
button{{width:100%;padding:13px;border:0;border-radius:12px;font-size:15px;font-weight:700;cursor:pointer;margin:6px 0}}
.gold{{background:#e2b45a;color:#0c0e14}} .sec{{background:#1d2231;color:#f0e9da;border:1px solid #2b3144}}
#msg{{margin-top:12px;font-size:14px;color:#4cd69e;min-height:20px}}
</style></head><body><div class="card">
<h1>Magium Cross-Save</h1>
<p>Connected to <b>{device_name}</b> over local Wi-Fi. Enter the 4-digit PIN shown on screen to transfer saves between your Android phone, iPad, and PC.</p>
<label>4-Digit PIN</label>
<input id="pin" type="tel" maxlength="4" placeholder="e.g. 4829">
<button class="gold" onclick="pull()">Copy Saves FROM {device_name}</button>
<textarea id="code" rows="5" placeholder="Paste your Magium Export-All save code here (from Android/Desktop Saves -> Export All)..."></textarea>
<button class="sec" onclick="push()">Send Save Code TO {device_name}</button>
<div id="msg"></div>
<script>
const m=t=>document.getElementById('msg').textContent=t;
async function pull(){{
  const pin=document.getElementById('pin').value.trim();
  const r=await fetch('/api/export?pin='+encodeURIComponent(pin));
  const t=await r.text();
  if(!r.ok){{m('Error: '+t);return;}}
  document.getElementById('code').value=t;
  try{{await navigator.clipboard.writeText(t);m('Copied full save bundle to clipboard! Paste into Import All on this device.');}}
  catch(_){{m('Loaded save bundle into box above — copy and paste into Import All.');}}
}}
async function push(){{
  const pin=document.getElementById('pin').value.trim();
  const body=document.getElementById('code').value.trim();
  if(!body){{m('Paste a save code first.');return;}}
  const r=await fetch('/api/import?pin='+encodeURIComponent(pin),{{method:'POST',body}});
  const t=await r.text();
  m(r.ok ? 'Sent! Tap "Apply Received Saves" on {device_name}.' : 'Error: '+t);
}}
</script></div></body></html>"#
    )
}
