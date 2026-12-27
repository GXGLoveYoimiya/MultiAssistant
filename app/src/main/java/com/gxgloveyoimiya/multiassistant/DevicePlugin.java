package com.gxgloveyoimiya.multiassistant;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 设备插件：一个 JSON 文件，写明“说什么话、给米家设备发什么指令”，不含可执行代码。
 * 格式说明见 docs/PLUGIN.md。这个类只做解析、检查和匹配，不依赖安卓界面，也不发指令。
 */
final class DevicePlugin {
    static final int FORMAT = 1;
    private static final int MAX_COMMANDS = 200;
    private static final int MAX_TEXT = 60;

    final String model, name, author, version;
    final List<Command> commands = new ArrayList<>();
    /** 示例说法：显示在模块里，导入时逐句检查能否匹配 */
    final List<String> examples = new ArrayList<>();
    private final JSONObject source;

    static final class Command {
        final List<Pattern> say = new ArrayList<>();
        final List<List<String>> vars = new ArrayList<>();
        final Map<String, int[]> numbers = new HashMap<>();
        JSONArray set, adjust;
        String reply;
        String topic;       // 说的是什么（如“风扇”），接着说下一句时可以省掉
    }

    /** 匹配结果：要写入的属性、要增减的属性和回答 */
    static final class Match {
        final DevicePlugin plugin;
        final JSONArray set, adjust;
        final String reply, topic;

        Match(DevicePlugin plugin, JSONArray set, JSONArray adjust, String reply, String topic) {
            this.plugin = plugin;
            this.set = set;
            this.adjust = adjust;
            this.reply = reply;
            this.topic = topic;
        }
    }

    /** 解析并检查插件，不合格时抛出带原因的异常 */
    DevicePlugin(JSONObject o) throws JSONException {
        source = o;
        if (o.optInt("format") != FORMAT) throw new JSONException("format must be " + FORMAT);
        model = o.getString("model");
        if (!model.matches("[a-z0-9_-]+\\.[a-z0-9_-]+\\.[a-z0-9_-]+")) throw new JSONException("invalid model: " + model);
        name = o.getString("name").trim();
        if (name.isEmpty()) throw new JSONException("name is empty");
        author = o.optString("author");
        version = o.optString("version");
        JSONArray cs = o.getJSONArray("commands");
        if (cs.length() == 0 || cs.length() > MAX_COMMANDS) throw new JSONException("commands must have 1 to " + MAX_COMMANDS + " items");
        for (int i = 0; i < cs.length(); i++) {
            try {
                commands.add(command(cs.getJSONObject(i), o.optString("topic")));
            } catch (Exception e) {
                throw new JSONException("commands[" + i + "]: " + e.getMessage());
            }
        }
        readExamples(o.optJSONArray("examples"));
    }

    private void readExamples(JSONArray a) throws JSONException {
        for (int i = 0; a != null && i < a.length(); i++) {
            String s = a.getString(i);
            if (match(java.util.Collections.singletonList(this), s) == null) {
                throw new JSONException("examples[" + i + "] matches no command: " + s);
            }
            examples.add(s);
        }
    }

    JSONObject toJson() {
        return source;
    }

    static List<DevicePlugin> parseAll(String json) {
        List<DevicePlugin> out = new ArrayList<>();
        if (json == null || json.isEmpty()) return out;
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                try {
                    out.add(new DevicePlugin(a.getJSONObject(i)));
                } catch (JSONException ignored) {       // 一个插件坏了不影响其他插件
                }
            }
        } catch (JSONException ignored) {
        }
        return out;
    }

    static Match match(List<DevicePlugin> plugins, String spoken) {
        if (spoken == null || spoken.length() > MAX_TEXT) return null;
        String raw = clean(spoken);
        String text = normalize(raw);
        for (DevicePlugin p : plugins) {
            for (Command c : p.commands) {
                Match m = p.match(c, text);
                if (m == null) m = p.match(c, raw);
                if (m != null) return m;
            }
        }
        return null;
    }

    /** 接着上一句说，省掉了设备名：在前面补上刚才说的东西再匹配，只认同一样东西的指令 */
    static Match matchFollowUp(Match last, String spoken) {
        if (last.topic.isEmpty() || spoken == null || spoken.length() > MAX_TEXT) return null;
        String text = normalize(clean(spoken)).replaceFirst("^(它|这个|那个)", "");
        int same = Math.min(last.topic.length(), text.length());
        while (!last.topic.endsWith(text.substring(0, same))) same--;       // “风扇灯” + “灯关掉” → “风扇灯关掉”
        if (same == text.length()) return null;
        for (Command c : last.plugin.commands) {
            if (!c.topic.equals(last.topic)) continue;
            Match m = last.plugin.match(c, last.topic + text.substring(same));
            if (m != null) return m;
        }
        return null;
    }

    private static String clean(String s) {
        return s.replaceAll("[\\p{P}\\p{S}\\s]", "").toLowerCase(java.util.Locale.ROOT);
    }

    /** 去掉客气话：“帮我把我的风扇打开一下” → “风扇打开” */
    static String normalize(String s) {
        // 不去掉单独的“吗”：“风扇开了吗”是在问状态，不是指令
        String t = s.replaceAll("一下子?|帮我|给我|替我", "")
                .replaceFirst("^(小爱同学|小爱)?你?(可以|能)(.+)吗$", "$3")       // “能把风扇打开吗”是请求
                .replaceFirst("^(小爱同学|小爱|请|麻烦你?|帮忙|能不能|可不可以|可以|能|我想要?|我要|现在|快|你|把|将|我的|我)+", "")
                .replaceFirst("(好不好|行不行|好吗|行吗|可以吗|了|吧|谢谢|呀|啊|呢|哦)+$", "");
        return t.isEmpty() ? s : t;
    }

    private Match match(Command c, String text) {
        for (int i = 0; i < c.say.size(); i++) {
            Matcher m = c.say.get(i).matcher(text);
            if (!m.matches()) continue;
            Map<String, Integer> values = new HashMap<>();
            boolean ok = true;
            List<String> names = c.vars.get(i);
            for (int g = 0; g < names.size() && ok; g++) {
                String digits = m.group(g + 1);
                Integer v = digits == null ? null : number(digits);
                int[] range = c.numbers.get(names.get(g));
                ok = v != null && (range == null || v >= range[0] && v <= range[1]);
                values.put(names.get(g), v);
            }
            if (!ok) continue;
            try {
                String reply = c.reply;
                for (Map.Entry<String, Integer> e : values.entrySet()) {
                    reply = reply.replace("{" + e.getKey() + "}", String.valueOf(e.getValue()));
                }
                return new Match(this, fill(c.set, values), c.adjust, reply, c.topic);
            } catch (JSONException e) {
                return null;
            }
        }
        return null;
    }

    private static JSONArray fill(JSONArray set, Map<String, Integer> values) throws JSONException {
        if (set == null) return null;
        JSONArray out = new JSONArray();
        for (int i = 0; i < set.length(); i++) {
            JSONObject o = new JSONObject(set.getJSONObject(i).toString());
            Object v = o.get("value");
            if (v instanceof String && ((String) v).matches("\\{\\w+\\}")) {
                String key = ((String) v).substring(1, ((String) v).length() - 1);
                o.put("value", (int) values.get(key));
            }
            out.put(o);
        }
        return out;
    }

    private static Command command(JSONObject o, String topic) throws JSONException {
        Command c = new Command();
        JSONObject nums = o.optJSONObject("numbers");
        if (nums != null) {
            for (java.util.Iterator<String> it = nums.keys(); it.hasNext(); ) {
                String k = it.next();
                JSONObject r = nums.getJSONObject(k);
                c.numbers.put(k, new int[]{r.getInt("min"), r.getInt("max")});
            }
        }
        JSONArray say = o.getJSONArray("say");
        if (say.length() == 0) throw new JSONException("say is empty");
        for (int i = 0; i < say.length(); i++) {
            List<String> vars = new ArrayList<>();
            c.say.add(compile(say.getString(i), vars));
            c.vars.add(vars);
        }
        c.set = o.optJSONArray("set");
        c.adjust = o.optJSONArray("adjust");
        if (c.set == null && c.adjust == null) throw new JSONException("set or adjust is required");
        for (int i = 0; c.set != null && i < c.set.length(); i++) {
            JSONObject p = c.set.getJSONObject(i);
            property(p);
            Object v = p.get("value");
            if (v instanceof String && ((String) v).startsWith("{")) {
                String key = ((String) v).replaceAll("[{}]", "");
                for (List<String> names : c.vars) {
                    if (!names.contains(key)) throw new JSONException("every phrase in say must contain {" + key + "}");
                }
            }
        }
        for (int i = 0; c.adjust != null && i < c.adjust.length(); i++) {
            JSONObject p = c.adjust.getJSONObject(i);
            property(p);
            p.getInt("by");
            if (p.getInt("min") > p.getInt("max")) throw new JSONException("min is greater than max");
        }
        c.reply = o.optString("reply", "好的");
        c.topic = o.optString("topic", topic);
        return c;
    }

    private static void property(JSONObject p) throws JSONException {
        p.getInt("siid");
        p.getInt("piid");
        int type = p.getInt("type");
        if (type < 0 || type > 10) throw new JSONException("invalid type: " + type);
    }

    /** 说法 → 正则：[可选]、(甲|乙)、{数字}，其余按字面 */
    private static Pattern compile(String say, List<String> vars) throws JSONException {
        StringBuilder r = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < say.length(); i++) {
            char ch = say.charAt(i);
            switch (ch) {
                case '[':
                case '(':
                    r.append("(?:");
                    depth++;
                    break;
                case ']':
                case ')':
                    r.append(ch == ']' ? ")?" : ")");
                    if (--depth < 0) throw new JSONException("unbalanced brackets: " + say);
                    break;
                case '|':
                    if (depth == 0) throw new JSONException("| must be inside brackets: " + say);
                    r.append('|');
                    break;
                case '{':
                    int end = say.indexOf('}', i);
                    if (end < 0) throw new JSONException("unbalanced braces: " + say);
                    vars.add(say.substring(i + 1, end));
                    r.append("([0-9零〇一二两三四五六七八九十百]{1,5})");
                    i = end;
                    break;
                default:
                    if (!Character.isWhitespace(ch)) r.append(Pattern.quote(String.valueOf(Character.toLowerCase(ch))));
            }
        }
        if (depth != 0) throw new JSONException("unbalanced brackets: " + say);
        Pattern p = Pattern.compile(r.toString());
        if (p.matcher("").matches()) throw new JSONException("phrase is entirely optional: " + say);
        return p;
    }

    /** 阿拉伯数字或 0～999 的中文数字，认不出返回 null */
    static Integer number(String s) {
        if (s.matches("[0-9]+")) return Integer.valueOf(s);
        int total = 0, cur = -1;
        for (char ch : s.toCharArray()) {
            int d = "零一二三四五六七八九".indexOf(ch);
            if (ch == '两') d = 2;
            if (ch == '〇') d = 0;
            if (d >= 0) {
                if (cur > 0) return null;       // 两个数字连着，如“三四”
                cur = d;
            } else if (ch == '十' || ch == '百') {
                total += (cur < 0 ? 1 : cur) * (ch == '十' ? 10 : 100);
                cur = -1;
            } else {
                return null;
            }
        }
        return total + Math.max(cur, 0);
    }
}
