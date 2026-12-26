use crate::model::{
    Choice, CondOp, Condition, ConditionDnf, Paragraph, Scene, SceneAchievement, SetVar,
};
use std::collections::{BTreeMap, HashMap};

pub fn parse_single_condition(raw: &str) -> Option<Condition> {
    let s = raw.trim();
    if s.is_empty() || s == "True" {
        return Some(Condition::AlwaysTrue);
    }

    // Match: <varName> <op> <int>
    let mut parts = s.split_whitespace();
    let var_name = parts.next()?.to_string();
    let op_str = parts.next()?;
    let val_str = parts.next()?;
    if parts.next().is_some() {
        return None;
    }

    let op = match op_str {
        ">" => CondOp::Gt,
        "<" => CondOp::Lt,
        ">=" => CondOp::Ge,
        "<=" => CondOp::Le,
        "==" => CondOp::Eq,
        "!=" => CondOp::Ne,
        _ => return None,
    };
    let value: i64 = val_str.parse().ok()?;
    Some(Condition::Compare {
        var_name,
        op,
        value,
    })
}

pub fn parse_conditions(raw: &str) -> Option<ConditionDnf> {
    let cleaned = raw.trim().replace('(', "").replace(')', "");
    if cleaned.is_empty() {
        return None;
    }
    let mut dnf = Vec::new();
    for or_group in cleaned.split(" || ") {
        let mut and_group = Vec::new();
        for atom in or_group.split(" && ") {
            if let Some(cond) = parse_single_condition(atom) {
                and_group.push(cond);
            }
        }
        if !and_group.is_empty() {
            dnf.push(and_group);
        }
    }
    if dnf.is_empty() {
        None
    } else {
        Some(dnf)
    }
}

fn parse_set_line(line: &str) -> Option<SetVar> {
    let rest = line.strip_prefix("set(")?;
    let close_idx = rest.find(')')?;
    let inside = &rest[..close_idx];
    let after = rest[close_idx + 1..].trim();

    let comma_idx = inside.find(',')?;
    let var_name = inside[..comma_idx].trim().to_string();
    let val_str = inside[comma_idx + 1..].trim().to_string();
    // Validate signed integer value
    val_str.parse::<i64>().ok()?;

    let conditions = if let Some(cond_str) = after.strip_prefix("if ") {
        parse_conditions(cond_str)
    } else {
        None
    };

    Some(SetVar {
        name: var_name,
        value: val_str,
        conditions,
    })
}

fn parse_achievement_line(line: &str) -> Option<SceneAchievement> {
    let rest = line.strip_prefix("achievement(\"")?;
    let close_paren = rest.rfind(')')?;
    let inside = &rest[..close_paren];
    let split_idx = inside.rfind("\",")?;
    let text = inside[..split_idx].to_string();
    let variable = inside[split_idx + 2..].trim().to_string();
    Some(SceneAchievement { text, variable })
}

fn parse_choice_line(line: &str) -> Option<Choice> {
    let rest = line.strip_prefix("choice(\"")?;

    // Find the closing ')' of choice(...), accounting for optional " if <cond>" suffix.
    // Note: choice text itself may contain parentheses or doubled quotes (e.g. `""I see no reason...""`),
    // so locate the `)` that is either at end-of-line or followed by ` if `.
    let (inside, cond_str_opt) = if let Some(if_pos) = rest.rfind(") if ") {
        (&rest[..if_pos], Some(&rest[if_pos + 5..]))
    } else if let Some(stripped) = rest.strip_suffix(')') {
        (stripped, None)
    } else {
        return None;
    };

    // Match JS greedy `choice\("(?<text>.*)", (?<target>...), ...` by splitting at the LAST `", `
    let quote_comma = inside.rfind("\", ")?;
    let text = inside[..quote_comma].to_string();
    let tail = &inside[quote_comma + 3..];

    // Tail format: `<target>, <setVariables>[, special:<special>]`
    let first_comma = tail.find(", ")?;
    let target = tail[..first_comma].trim().to_string();
    let mut vars_part = tail[first_comma + 2..].trim();

    let mut special = None;
    if let Some(sp_idx) = vars_part.find("special:") {
        special = Some(vars_part[sp_idx + 8..].trim().to_string());
        vars_part = vars_part[..sp_idx].trim().trim_end_matches(',').trim();
    }

    let mut set_variables = BTreeMap::new();
    if !vars_part.is_empty() {
        for assignment in vars_part.split(", ") {
            if let Some(eq_idx) = assignment.find(" = ") {
                let k = assignment[..eq_idx].trim();
                let v = assignment[eq_idx + 3..].trim();
                if !k.is_empty() {
                    set_variables.insert(k.to_string(), v.to_string());
                }
            }
        }
    }

    let conditions = cond_str_opt.and_then(parse_conditions);

    Some(Choice {
        text,
        target,
        set_variables,
        special,
        conditions,
    })
}

fn parse_if_line(line: &str) -> Option<Option<ConditionDnf>> {
    let rest = line.strip_prefix("#if(")?;
    let close_idx = rest.rfind(')')?;
    let cond_str = &rest[..close_idx];
    Some(parse_conditions(cond_str))
}

/// Parses a `.magium` chapter file into a map of `scene_id -> Scene`.
pub fn parse_magium_chapter(content: &str) -> HashMap<String, Scene> {
    let mut scenes: Vec<Scene> = Vec::new();
    let mut current_scene: Option<Scene> = None;
    let mut current_para_lines: Vec<String> = Vec::new();
    let mut current_para_cond: Option<ConditionDnf> = None;
    let mut skip_blank_after_text = false;

    let flush_paragraph =
        |scene_opt: &mut Option<Scene>, lines: &mut Vec<String>, cond: &mut Option<ConditionDnf>| {
            if !lines.is_empty() {
                if let Some(scene) = scene_opt.as_mut() {
                    let joined = lines.join("\n");
                    if !joined.trim().is_empty() {
                        scene.paragraphs.push(Paragraph {
                            text: joined,
                            conditions: cond.take(),
                        });
                    } else {
                        *cond = None;
                    }
                }
                lines.clear();
            } else {
                *cond = None;
            }
        };

    for raw_line in content.lines() {
        let line = raw_line.trim_end_matches('\r');

        if let Some(id_rest) = line.strip_prefix("ID: ") {
            flush_paragraph(&mut current_scene, &mut current_para_lines, &mut current_para_cond);
            if let Some(scene) = current_scene.take() {
                scenes.push(scene);
            }
            current_scene = Some(Scene {
                id: id_rest.trim().to_string(),
                paragraphs: Vec::new(),
                set_variables: Vec::new(),
                choices: Vec::new(),
                achievements: Vec::new(),
            });
            skip_blank_after_text = false;
        } else if line.starts_with("TEXT") {
            skip_blank_after_text = true;
        } else if skip_blank_after_text {
            skip_blank_after_text = false;
        } else if let Some(sv) = parse_set_line(line) {
            if let Some(scene) = current_scene.as_mut() {
                scene.set_variables.push(sv);
            }
        } else if let Some(ach) = parse_achievement_line(line) {
            if let Some(scene) = current_scene.as_mut() {
                scene.achievements.push(ach);
            }
        } else if let Some(choice) = parse_choice_line(line) {
            flush_paragraph(&mut current_scene, &mut current_para_lines, &mut current_para_cond);
            if let Some(scene) = current_scene.as_mut() {
                scene.choices.push(choice);
            }
        } else if let Some(cond) = parse_if_line(line) {
            flush_paragraph(&mut current_scene, &mut current_para_lines, &mut current_para_cond);
            current_para_cond = cond;
        } else if line.starts_with('}') {
            flush_paragraph(&mut current_scene, &mut current_para_lines, &mut current_para_cond);
        } else {
            current_para_lines.push(line.to_string());
        }
    }

    flush_paragraph(&mut current_scene, &mut current_para_lines, &mut current_para_cond);
    if let Some(scene) = current_scene.take() {
        scenes.push(scene);
    }

    let mut map = HashMap::with_capacity(scenes.len());
    for scene in scenes {
        map.insert(scene.id.clone(), scene);
    }
    map
}
