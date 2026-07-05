import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal JSON helpers. The project intentionally avoids pulling in an
 * external JSON library (Gson/Jackson) so the backend has zero build
 * dependencies beyond the JDK + the PostgreSQL driver jar at runtime.
 *
 * This is enough for this app's needs: building JSON responses, and
 * parsing the simple flat JSON objects the frontend sends in request
 * bodies, e.g. {"name":"Asha Menon","rollNumber":"CS101"}.
 */
public class JsonUtil {

    public static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Formats a double with 2 decimal places, without trailing ".00" noise removed (keeps JSON simple). */
    public static String num(double d) {
        return String.format("%.2f", d);
    }

    /**
     * Parses a single flat JSON object (no nested objects/arrays) into a
     * String-to-String map. Good enough for request bodies like
     * {"name":"Asha Menon","rollNumber":"CS101"} or {"subject":"Physics","score":85}.
     */
    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) {
            return map;
        }
        String body = json.trim();
        if (body.startsWith("{")) {
            body = body.substring(1);
        }
        if (body.endsWith("}")) {
            body = body.substring(0, body.length() - 1);
        }
        if (body.trim().isEmpty()) {
            return map;
        }

        int i = 0;
        int n = body.length();
        while (i < n) {
            while (i < n && (Character.isWhitespace(body.charAt(i)) || body.charAt(i) == ',')) {
                i++;
            }
            if (i >= n || body.charAt(i) != '"') {
                break;
            }
            i++; // skip opening quote of key
            StringBuilder key = new StringBuilder();
            while (i < n && body.charAt(i) != '"') {
                key.append(body.charAt(i));
                i++;
            }
            i++; // skip closing quote of key

            while (i < n && (Character.isWhitespace(body.charAt(i)) || body.charAt(i) == ':')) {
                i++;
            }

            StringBuilder value = new StringBuilder();
            if (i < n && body.charAt(i) == '"') {
                i++; // skip opening quote of value
                while (i < n && body.charAt(i) != '"') {
                    if (body.charAt(i) == '\\' && i + 1 < n) {
                        i++;
                    }
                    value.append(body.charAt(i));
                    i++;
                }
                i++; // skip closing quote of value
            } else {
                while (i < n && body.charAt(i) != ',' && body.charAt(i) != '}') {
                    value.append(body.charAt(i));
                    i++;
                }
            }
            map.put(key.toString().trim(), value.toString().trim());
        }
        return map;
    }
}
