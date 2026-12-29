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
    private final String vocabulary;        // 所有说法里出现过的字
    final List<Command> commands = new ArrayList<>();
    /** 示例说法：显示在模块里，导入时逐句检查能否匹配 */
    final List<String> examples = new ArrayList<>();
    private final JSONObject source;

    static final class Command {
        final List<Pattern> say = new ArrayList<>();
        final List<List<String>> vars = new ArrayList<>();
        final Map<String, int[]> numbers = new HashMap<>();
        final List<Pattern> words = new ArrayList<>();      // 关键词，每组出现一个就算对上
        Pattern except;
        JSONArray set, adjust;
        String reply;
        String topic;       // 说的是什么（如“风扇”），接着说下一句时可以省掉

        /** 只写一个布尔值，即单纯的开或关 */
        boolean isToggle() {
            return adjust == null && set.length() == 1 && set.optJSONObject(0).opt("value") instanceof Boolean;
        }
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
        StringBuilder words = new StringBuilder(DIGITS + "呃嗯额哦噢哎诶啊唉那个这就是对不错说也来吧我整干造弄把给儿喽呗咧嘛了");
        for (int i = 0; i < cs.length(); i++) {
            JSONArray say = cs.getJSONObject(i).getJSONArray("say");
            JSONArray groups = cs.getJSONObject(i).optJSONArray("words");
            for (int j = 0; groups != null && j < groups.length(); j++) words.append(groups.getString(j).replaceAll("\\{\\w+\\}|\\|", ""));
            for (int j = 0; j < say.length(); j++) words.append(say.getString(j).replaceAll("\\{\\w+\\}|[\\[\\]()|\\s]", ""));
        }
        vocabulary = words.toString().toLowerCase(java.util.Locale.ROOT);
        readExamples(o.optJSONArray("examples"));
    }

    private void readExamples(JSONArray a) throws JSONException {
        for (int i = 0; a != null && i < a.length(); i++) {
            String s = a.getString(i);
            List<DevicePlugin> self = java.util.Collections.singletonList(this);
            Match m = match(self, s);
            if (m == null) m = matchWords(self, s, null);
            if (m == null || m.set == null && m.adjust == null) {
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
        return last.plugin.matchTopic(last.topic, text);
    }

    private Match matchTopic(String topic, String text) {
        int same = Math.min(topic.length(), text.length());
        while (!topic.endsWith(text.substring(0, same))) same--;       // “风扇灯” + “灯关掉” → “风扇灯关掉”
        if (same == text.length()) return null;
        for (Command c : commands) {
            if (!c.topic.equals(topic)) continue;
            Match m = match(c, topic + text.substring(same));
            if (m != null) return m;
        }
        return null;
    }

    private static final String DIGITS = "0123456789零〇一二两三四五六七八九十百";

    /** 出现这些说法时不猜：否定、提问、定时，或者说的是别的东西 */
    private static final Pattern REFUSE = Pattern.compile("不要|别|甭|白[开关]|不用|不想|不许|不准|不能|不必|没让|[开关]不|不[开关]|坏了|吗|什么|怎么|咋|为何|几|多少|哪|谁"
            + "|是不是|对不对|有没有|[开关]没|[开关]着|(?<!还)是[开关]|关于|有关|开始|如果|要是|的话|时候|之后|以后|等会|待会|一会|等一下|分钟|小时|秒|明天|今晚|早上|晚上"
            + "|([0-9零二两三四五六七八九十]|十一)点|定时|提醒|闹钟|搜|查|播放|歌|音乐|音量|声音|视频|图片|照片|屏幕|字体|买|价格|多贵|说明|推荐|故事|新闻"
            + "|和|跟|还有|以及|顺便|同时");
    /** 别的设备。说在前面的当作口误（“把空调……把风扇打开”），说在后面的就不猜 */
    private static final Pattern OTHERS = Pattern.compile("空调|电视|窗帘|净化器|加湿器|除湿机|扫地机|音箱|热水器|插座|冰箱|洗衣机|手机|电脑|台灯|吊灯|吸顶灯|顶灯|夜灯|床头灯|灯带|灯泡|手电筒?");
    /** 省掉设备名时，这些说明指的不是刚才那台设备 */
    private static final Pattern ELSEWHERE = Pattern.compile("客厅|卧室|厨房|房间|走廊|过道|阳台|书房|浴室|厕所|卫生间|餐厅|玄关|所有|全部|家里");

    /**
     * 整句对不上任何说法时，只看关键词，不管语序和中间夹了什么话。改口、重复时以最后说的为准。
     * 说的确实是这台设备、但还是听不懂时，返回一个只有回答、不执行任何操作的结果。
     */
    static Match matchWords(List<DevicePlugin> plugins, String spoken, Match last) {
        if (spoken == null || spoken.length() > MAX_TEXT) return null;
        String text = normalize(clean(spoken)).replaceAll("能不能|可不可以|(?<!打)开关(?![掉上了闭])", "")
                // 催促的“快点把……”不是要风扇转快
                .replaceAll("^快一?点儿?|快一?点儿?(?=把|给|打开|开|关|整|闭)|赶紧|赶快|麻溜儿?[的地]?|利索儿?[的地]?", "")
                .replace("贼拉", "贼").replaceAll("(掉到|调道|跳到)", "调到").replaceAll("(?<=[" + DIGITS + "])[当党荡]", "档");
        if (text.matches(".*不是(让|要|叫|想|说).*")) return null;
        Matcher fix = Pattern.compile("不对|说错了?|错了|我是说|我说的是|应该是|不是").matcher(text);
        int from = 0;       // 明说了改口，前面说的操作都不算数，只用来判断在说哪样东西
        while (fix.find()) {
            if (fix.start() > 0 && !"是对".contains(text.substring(fix.start() - 1, fix.start()))) from = fix.end();
        }
        if (REFUSE.matcher(text.substring(from)).find()) return null;
        Matcher others = OTHERS.matcher(text);
        int other = 0;
        while (others.find()) other = others.end();
        boolean slip = other > from;
        from = Math.max(from, other);
        for (DevicePlugin p : plugins) {
            if (slip && p.topicIn(text.substring(from)) == null) continue;      // 最后说的是别的设备
            Match m = p.matchWords(text, from, null);
            // “打开空调，不对，风扇”：改口后只说了设备，操作沿用前面的
            if (m == null && from > 0 && p.topicIn(text.substring(from)) != null) m = p.matchWords(text, 0, null);
            if (m == null && last != null && last.plugin == p && !last.topic.isEmpty() && !ELSEWHERE.matcher(text).find()
                    && (p.known(text.substring(from)) || p.mentions(text, last))) {
                m = p.matchWords(last.topic + text, from == 0 ? 0 : from + last.topic.length(), last.topic);
            }
            if (m != null) return m;
            if (p.mentions(text, last) && p.known(text)) return new Match(p, null, null, "没听清，请再说一次", last == null ? "" : last.topic);
        }
        return null;
    }

    private Match matchWords(String text, int from, String topic) {
        Command toggle = null, other = null;        // 单纯的开关；其他操作
        int toggleAt = -1, otherAt = -1;
        String number = null;
        for (Command c : commands) {
            int n = c.words.size();
            if (n == 0 || topic != null && !topic.equals(c.topic)) continue;
            if (c.except != null && c.except.matcher(text).find()) continue;
            boolean all = true;
            for (int i = 0; i < n - 1 && all; i++) all = c.words.get(i).matcher(text).find();
            if (!all) continue;
            Matcher m = c.words.get(n - 1).matcher(text);       // 最后一组是操作，取最后一次出现的
            int at = -1;
            String digits = null;
            for (int k = from; k < text.length() && m.find(k); k = m.start() + 1) {
                String d = null;
                boolean inside = false;     // 从一个数字中间开始的不算：“十二档”不是“二档”
                for (int g = 1; g <= m.groupCount(); g++) {
                    if (m.group(g) == null) continue;
                    d = m.group(g);
                    inside = m.start(g) > 0 && DIGITS.indexOf(text.charAt(m.start(g) - 1)) >= 0;
                }
                if (inside) continue;
                at = m.end();
                digits = d;
            }
            if (at < 0) continue;
            if (c.isToggle()) {
                if (at > toggleAt) {
                    toggle = c;
                    toggleAt = at;
                }
            } else if (at > otherAt) {
                other = c;
                otherAt = at;
                number = digits;
            }
        }
        if (toggle == null && other == null) return null;
        // “三档打开”是要三档；“最大，关掉”是要关
        Command c = other == null || toggle != null && !toggle.set.optJSONObject(0).optBoolean("value") && toggleAt > otherAt ? toggle : other;
        Map<String, Integer> values = new HashMap<>();
        String reply = c.reply;
        for (Map.Entry<String, int[]> e : c == other ? c.numbers.entrySet() : new HashMap<String, int[]>().entrySet()) {
            Integer v = number == null ? null : number(number);
            if (v == null && number != null) v = number(number.substring(number.length() - 1));      // “三四档”按四档
            int[] range = e.getValue();
            if (v == null) return null;
            if (v < range[0] || v > range[1]) return new Match(this, null, null, "只能设为 " + range[0] + " 到 " + range[1], c.topic);
            values.put(e.getKey(), v);
            reply = reply.replace("{" + e.getKey() + "}", String.valueOf(v));
        }
        try {
            return new Match(this, fill(c.set, values), c.adjust, reply, c.topic);
        } catch (JSONException e) {
            return null;
        }
    }

    /** 话里提到了这台设备；接着说时，提到刚才那样东西的最后一个字（“灯”）也算 */
    boolean mentions(String spoken, Match last) {
        return topicIn(spoken) != null || last != null && last.plugin == this && !last.topic.isEmpty()
                && spoken.indexOf(last.topic.charAt(last.topic.length() - 1)) >= 0;
    }

    /** 话里最后提到的是哪样东西 */
    private String topicIn(String text) {
        String t = text.replaceAll("[的上面]", ""), found = null;
        int at = -1;
        for (Command c : commands) {
            int i = c.topic.isEmpty() ? -1 : t.lastIndexOf(c.topic);
            if (i > at || i >= 0 && i == at && c.topic.length() > found.length()) {
                at = i;
                found = c.topic;
            }
        }
        return found;
    }

    private boolean known(String text) {
        for (char ch : text.toCharArray()) {
            if (vocabulary.indexOf(ch) < 0) return false;
        }
        return true;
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
        JSONArray words = o.optJSONArray("words");
        for (int i = 0; words != null && i < words.length(); i++) {
            List<String> vars = new ArrayList<>();
            c.words.add(compile("(" + words.getString(i) + ")", vars));
            if (!vars.isEmpty() && i < words.length() - 1) throw new JSONException("only the last item of words can contain a number");
            if (i == words.length() - 1 && vars.isEmpty() != c.numbers.isEmpty()) throw new JSONException("the last item of words must contain the number");
        }
        if (!o.optString("except").isEmpty()) c.except = compile("(" + o.getString("except") + ")", new ArrayList<>());
        c.set = o.optJSONArray("set");
        c.adjust = o.optJSONArray("adjust");
        if (c.set == null && c.adjust == null) throw new JSONException("set or adjust is required");
        for (int i = 0; c.set != null && i < c.set.length(); i++) {
            JSONObject p = c.set.getJSONObject(i);
            property(p);
            Object v = p.get("value");
            if (v instanceof String && ((String) v).startsWith("{")) {
                String key = ((String) v).replaceAll("[{}]", "");
                if (words != null && !c.numbers.containsKey(key)) throw new JSONException("numbers must define {" + key + "}");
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
