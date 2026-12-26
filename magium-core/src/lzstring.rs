//! Pure-Rust implementation of Pieroxy's `LZString.compressToBase64` and
//! `LZString.decompressFromBase64`, 100% compatible with `magium-dev` web/Electron saves.

use std::collections::{HashMap, HashSet};

const KEY_STR_BASE64: &[u8; 65] =
    b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=";

fn get_base_value(c: u8) -> Option<u32> {
    KEY_STR_BASE64
        .iter()
        .position(|&b| b == c)
        .map(|i| i as u32)
}

pub fn compress_to_base64(input: &str) -> String {
    if input.is_empty() {
        return String::new();
    }
    let mut res = compress_internal(input, 6, |a| KEY_STR_BASE64[a as usize] as char);
    match res.len() % 4 {
        0 => res,
        1 => {
            res.push_str("===");
            res
        }
        2 => {
            res.push_str("==");
            res
        }
        3 => {
            res.push('=');
            res
        }
        _ => unreachable!(),
    }
}

pub fn decompress_from_base64(input: &str) -> Option<String> {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return Some(String::new());
    }
    let bytes = trimmed.as_bytes();
    decompress_internal(bytes.len(), 32, |index| {
        get_base_value(bytes[index]).unwrap_or(0)
    })
}

fn compress_internal<F>(uncompressed: &str, bits_per_char: u32, get_char_from_int: F) -> String
where
    F: Fn(u32) -> char,
{
    let utf16: Vec<u16> = uncompressed.encode_utf16().collect();
    let mut context_dictionary: HashMap<Vec<u16>, u32> = HashMap::new();
    let mut context_dictionary_to_create: HashSet<Vec<u16>> = HashSet::new();
    let mut context_w: Vec<u16> = Vec::new();
    let mut context_enlarge_in: i32 = 2;
    let mut context_dict_size: u32 = 3;
    let mut context_num_bits: u32 = 2;
    let mut context_data: String = String::new();
    let mut context_data_val: u32 = 0;
    let mut context_data_position: u32 = 0;

    let write_bit = |bit: u32,
                     data_val: &mut u32,
                     data_pos: &mut u32,
                     data: &mut String| {
        *data_val = (*data_val << 1) | (bit & 1);
        if *data_pos == bits_per_char - 1 {
            *data_pos = 0;
            data.push(get_char_from_int(*data_val));
            *data_val = 0;
        } else {
            *data_pos += 1;
        }
    };

    let write_bits = |mut value: u32,
                      num_bits: u32,
                      data_val: &mut u32,
                      data_pos: &mut u32,
                      data: &mut String| {
        for _ in 0..num_bits {
            write_bit(value & 1, data_val, data_pos, data);
            value >>= 1;
        }
    };

    for &code_unit in &utf16 {
        let context_c = vec![code_unit];
        if !context_dictionary.contains_key(&context_c) {
            context_dictionary.insert(context_c.clone(), context_dict_size);
            context_dict_size += 1;
            context_dictionary_to_create.insert(context_c.clone());
        }

        let mut context_wc = context_w.clone();
        context_wc.push(code_unit);

        if context_dictionary.contains_key(&context_wc) {
            context_w = context_wc;
        } else {
            if context_dictionary_to_create.contains(&context_w) {
                let first = context_w[0] as u32;
                if first < 256 {
                    write_bits(0, context_num_bits, &mut context_data_val, &mut context_data_position, &mut context_data);
                    write_bits(first, 8, &mut context_data_val, &mut context_data_position, &mut context_data);
                } else {
                    write_bits(1, context_num_bits, &mut context_data_val, &mut context_data_position, &mut context_data);
                    write_bits(first, 16, &mut context_data_val, &mut context_data_position, &mut context_data);
                }
                context_enlarge_in -= 1;
                if context_enlarge_in == 0 {
                    context_enlarge_in = 1 << context_num_bits;
                    context_num_bits += 1;
                }
                context_dictionary_to_create.remove(&context_w);
            } else {
                let val = context_dictionary[&context_w];
                write_bits(val, context_num_bits, &mut context_data_val, &mut context_data_position, &mut context_data);
            }
            context_enlarge_in -= 1;
            if context_enlarge_in == 0 {
                context_enlarge_in = 1 << context_num_bits;
                context_num_bits += 1;
            }
            context_dictionary.insert(context_wc, context_dict_size);
            context_dict_size += 1;
            context_w = context_c;
        }
    }

    if !context_w.is_empty() {
        if context_dictionary_to_create.contains(&context_w) {
            let first = context_w[0] as u32;
            if first < 256 {
                write_bits(0, context_num_bits, &mut context_data_val, &mut context_data_position, &mut context_data);
                write_bits(first, 8, &mut context_data_val, &mut context_data_position, &mut context_data);
            } else {
                write_bits(1, context_num_bits, &mut context_data_val, &mut context_data_position, &mut context_data);
                write_bits(first, 16, &mut context_data_val, &mut context_data_position, &mut context_data);
            }
            context_enlarge_in -= 1;
            if context_enlarge_in == 0 {
                context_enlarge_in = 1 << context_num_bits;
                context_num_bits += 1;
            }
            context_dictionary_to_create.remove(&context_w);
        } else {
            let val = context_dictionary[&context_w];
            write_bits(val, context_num_bits, &mut context_data_val, &mut context_data_position, &mut context_data);
        }
        context_enlarge_in -= 1;
        if context_enlarge_in == 0 {
            context_num_bits += 1;
        }
    }

    // End-of-stream marker (2)
    write_bits(2, context_num_bits, &mut context_data_val, &mut context_data_position, &mut context_data);

    // Flush remaining bits
    loop {
        context_data_val <<= 1;
        if context_data_position == bits_per_char - 1 {
            context_data.push(get_char_from_int(context_data_val));
            break;
        } else {
            context_data_position += 1;
        }
    }

    context_data
}

fn decompress_internal<F>(length: usize, reset_value: u32, get_next_value: F) -> Option<String>
where
    F: Fn(usize) -> u32,
{
    if length == 0 {
        return Some(String::new());
    }

    let mut dictionary: Vec<Vec<u16>> = vec![vec![0], vec![1], vec![2]];
    let mut enlarge_in: i32 = 4;
    let mut dict_size: usize = 4;
    let mut num_bits: u32 = 3;
    let mut result: Vec<u16> = Vec::new();

    let mut data_val: u32 = get_next_value(0);
    let mut data_position: u32 = reset_value;
    let mut data_index: usize = 1;

    let read_bits = |max_power_bits: u32,
                     d_val: &mut u32,
                     d_pos: &mut u32,
                     d_idx: &mut usize|
     -> u32 {
        let mut bits: u32 = 0;
        let maxpower: u32 = 1 << max_power_bits;
        let mut power: u32 = 1;
        while power != maxpower {
            let resb = *d_val & *d_pos;
            *d_pos >>= 1;
            if *d_pos == 0 {
                *d_pos = reset_value;
                if *d_idx < length {
                    *d_val = get_next_value(*d_idx);
                    *d_idx += 1;
                } else {
                    *d_val = 0;
                }
            }
            if resb > 0 {
                bits |= power;
            }
            power <<= 1;
        }
        bits
    };

    let next = read_bits(2, &mut data_val, &mut data_position, &mut data_index);
    let c: Vec<u16> = match next {
        0 => vec![read_bits(8, &mut data_val, &mut data_position, &mut data_index) as u16],
        1 => vec![read_bits(16, &mut data_val, &mut data_position, &mut data_index) as u16],
        2 => return Some(String::new()),
        _ => return None,
    };

    dictionary.push(c.clone()); // index 3
    let mut w = c.clone();
    result.extend_from_slice(&c);

    loop {
        if data_index > length {
            return Some(String::new());
        }

        let mut c_code = read_bits(num_bits, &mut data_val, &mut data_position, &mut data_index) as usize;
        match c_code {
            0 => {
                let ch = read_bits(8, &mut data_val, &mut data_position, &mut data_index) as u16;
                dictionary.push(vec![ch]);
                c_code = dict_size;
                dict_size += 1;
                enlarge_in -= 1;
            }
            1 => {
                let ch = read_bits(16, &mut data_val, &mut data_position, &mut data_index) as u16;
                dictionary.push(vec![ch]);
                c_code = dict_size;
                dict_size += 1;
                enlarge_in -= 1;
            }
            2 => {
                return String::from_utf16(&result).ok();
            }
            _ => {}
        }

        if enlarge_in == 0 {
            enlarge_in = 1 << num_bits;
            num_bits += 1;
        }

        let entry = if c_code < dictionary.len() {
            dictionary[c_code].clone()
        } else if c_code == dict_size {
            let mut next_entry = w.clone();
            next_entry.push(w[0]);
            next_entry
        } else {
            return None;
        };

        result.extend_from_slice(&entry);

        let mut dict_entry = w.clone();
        dict_entry.push(entry[0]);
        dictionary.push(dict_entry);
        dict_size += 1;
        enlarge_in -= 1;

        w = entry;

        if enlarge_in == 0 {
            enlarge_in = 1 << num_bits;
            num_bits += 1;
        }
    }
}
