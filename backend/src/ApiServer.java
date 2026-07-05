import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Student Grade Tracker - backend server.
 *
 * Serves a small REST API (JSON, backed by PostgreSQL via StudentDAO) AND
 * the static frontend (HTML/CSS/JS) on the same port, so the browser can
 * just open http://localhost:8080 with no CORS setup required.
 *
 * Endpoints:
 *   GET    /api/students              -> list of students (with their scores)
 *   POST   /api/students              -> create student   {"name":"..","rollNumber":".."}
 *   DELETE /api/students/{id}         -> delete a student (and their scores)
 *   POST   /api/students/{id}/scores  -> add a score       {"subject":"..","score":85}
 *   DELETE /api/scores/{id}           -> delete a single score entry
 *   GET    /api/summary               -> class-wide average / highest / lowest report
 */
public class ApiServer {

    private static final int PORT = 8080;
    private static final StudentDAO dao = new StudentDAO();

    // Where the static frontend files (index.html, style.css, script.js) live.
    // Defaults to "../frontend" because the server is normally launched from backend/.
    private static final String FRONTEND_DIR =
            System.getenv().getOrDefault("FRONTEND_DIR", "../frontend");

    private static final Pattern STUDENT_ID_PATH = Pattern.compile("^/api/students/(\\d+)$");
    private static final Pattern STUDENT_SCORES_PATH = Pattern.compile("^/api/students/(\\d+)/scores$");
    private static final Pattern SCORE_ID_PATH = Pattern.compile("^/api/scores/(\\d+)$");

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/", new RootHandler());
        server.setExecutor(null);
        server.start();
        System.out.println("Student Grade Tracker backend running at http://localhost:" + PORT);
        System.out.println("Frontend served from: " + new File(FRONTEND_DIR).getAbsolutePath());
    }

    /** Single entry point that routes every request, API or static file. */
    static class RootHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            addCorsHeaders(exchange);
            if ("OPTIONS".equalsIgnoreCase(method)) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            Matcher studentScoresMatcher = STUDENT_SCORES_PATH.matcher(path);
            Matcher studentIdMatcher = STUDENT_ID_PATH.matcher(path);
            Matcher scoreIdMatcher = SCORE_ID_PATH.matcher(path);

            try {
                if (path.equals("/api/students") && method.equals("GET")) {
                    handleGetStudents(exchange);
                } else if (path.equals("/api/students") && method.equals("POST")) {
                    handleAddStudent(exchange);
                } else if (path.equals("/api/summary") && method.equals("GET")) {
                    handleSummary(exchange);
                } else if (studentScoresMatcher.matches() && method.equals("POST")) {
                    handleAddScore(exchange, studentScoresMatcher);
                } else if (studentIdMatcher.matches() && method.equals("DELETE")) {
                    handleDeleteStudent(exchange, studentIdMatcher);
                } else if (studentIdMatcher.matches() && method.equals("GET")) {
                    handleGetStudent(exchange, studentIdMatcher);
                } else if (scoreIdMatcher.matches() && method.equals("DELETE")) {
                    handleDeleteScore(exchange, scoreIdMatcher);
                } else if (path.startsWith("/api/")) {
                    sendJson(exchange, 404, "{\"error\":\"Unknown endpoint\"}");
                } else {
                    serveStaticFile(exchange, path);
                }
            } catch (SQLException e) {
                sendJson(exchange, 500, "{\"error\":\"" + JsonUtil.escape(e.getMessage()) + "\"}");
            } catch (Exception e) {
                sendJson(exchange, 400, "{\"error\":\"" + JsonUtil.escape(e.getMessage()) + "\"}");
            }
        }
    }

    // ---------------------------------------------------------------- API handlers

    private static void handleGetStudents(HttpExchange exchange) throws IOException, SQLException {
        List<Student> students = dao.getAllStudents();
        sendJson(exchange, 200, studentsToJson(students));
    }

    private static void handleGetStudent(HttpExchange exchange, Matcher m) throws IOException, SQLException {
        int id = Integer.parseInt(m.group(1));
        Student s = dao.getStudentById(id);
        if (s == null) {
            sendJson(exchange, 404, "{\"error\":\"Student not found\"}");
            return;
        }
        sendJson(exchange, 200, studentToJson(s));
    }

    private static void handleAddStudent(HttpExchange exchange) throws IOException, SQLException {
        Map<String, String> body = JsonUtil.parseFlatObject(readBody(exchange));
        String name = body.get("name");
        String rollNumber = body.get("rollNumber");
        if (isBlank(name) || isBlank(rollNumber)) {
            sendJson(exchange, 400, "{\"error\":\"name and rollNumber are required\"}");
            return;
        }
        Student created = dao.addStudent(name.trim(), rollNumber.trim());
        sendJson(exchange, 201, studentToJson(created));
    }

    private static void handleDeleteStudent(HttpExchange exchange, Matcher m) throws IOException, SQLException {
        int id = Integer.parseInt(m.group(1));
        boolean deleted = dao.deleteStudent(id);
        if (!deleted) {
            sendJson(exchange, 404, "{\"error\":\"Student not found\"}");
            return;
        }
        sendJson(exchange, 200, "{\"deleted\":true}");
    }

    private static void handleAddScore(HttpExchange exchange, Matcher m) throws IOException, SQLException {
        int studentId = Integer.parseInt(m.group(1));
        Map<String, String> body = JsonUtil.parseFlatObject(readBody(exchange));
        String subject = body.get("subject");
        String scoreStr = body.get("score");
        if (isBlank(subject) || isBlank(scoreStr)) {
            sendJson(exchange, 400, "{\"error\":\"subject and score are required\"}");
            return;
        }
        double score;
        try {
            score = Double.parseDouble(scoreStr);
        } catch (NumberFormatException e) {
            sendJson(exchange, 400, "{\"error\":\"score must be a number\"}");
            return;
        }
        if (score < 0 || score > 100) {
            sendJson(exchange, 400, "{\"error\":\"score must be between 0 and 100\"}");
            return;
        }
        if (dao.getStudentById(studentId) == null) {
            sendJson(exchange, 404, "{\"error\":\"Student not found\"}");
            return;
        }
        ScoreEntry entry = dao.addScore(studentId, subject.trim(), score);
        sendJson(exchange, 201, scoreToJson(entry));
    }

    private static void handleDeleteScore(HttpExchange exchange, Matcher m) throws IOException, SQLException {
        int scoreId = Integer.parseInt(m.group(1));
        boolean deleted = dao.deleteScore(scoreId);
        if (!deleted) {
            sendJson(exchange, 404, "{\"error\":\"Score not found\"}");
            return;
        }
        sendJson(exchange, 200, "{\"deleted\":true}");
    }

    /** Class-wide summary report: total students, class average, and the single highest/lowest score. */
    private static void handleSummary(HttpExchange exchange) throws IOException, SQLException {
        List<Student> students = dao.getAllStudents();

        int totalScoreEntries = 0;
        double sumOfAllScores = 0;
        ScoreEntry highestEntry = null;
        String highestStudentName = null;
        ScoreEntry lowestEntry = null;
        String lowestStudentName = null;

        for (Student s : students) {
            for (ScoreEntry entry : s.getScores()) {
                totalScoreEntries++;
                sumOfAllScores += entry.getScore();
                if (highestEntry == null || entry.getScore() > highestEntry.getScore()) {
                    highestEntry = entry;
                    highestStudentName = s.getName();
                }
                if (lowestEntry == null || entry.getScore() < lowestEntry.getScore()) {
                    lowestEntry = entry;
                    lowestStudentName = s.getName();
                }
            }
        }

        double classAverage = totalScoreEntries == 0 ? 0.0 : sumOfAllScores / totalScoreEntries;

        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"totalStudents\":").append(students.size()).append(",");
        json.append("\"totalScoreEntries\":").append(totalScoreEntries).append(",");
        json.append("\"classAverage\":").append(JsonUtil.num(classAverage)).append(",");
        if (highestEntry != null) {
            json.append("\"highest\":{")
                .append("\"student\":\"").append(JsonUtil.escape(highestStudentName)).append("\",")
                .append("\"subject\":\"").append(JsonUtil.escape(highestEntry.getSubject())).append("\",")
                .append("\"score\":").append(JsonUtil.num(highestEntry.getScore()))
                .append("},");
            json.append("\"lowest\":{")
                .append("\"student\":\"").append(JsonUtil.escape(lowestStudentName)).append("\",")
                .append("\"subject\":\"").append(JsonUtil.escape(lowestEntry.getSubject())).append("\",")
                .append("\"score\":").append(JsonUtil.num(lowestEntry.getScore()))
                .append("},");
        } else {
            json.append("\"highest\":null,\"lowest\":null,");
        }
        json.append("\"students\":").append(studentsToJson(students));
        json.append("}");

        sendJson(exchange, 200, json.toString());
    }

    // ---------------------------------------------------------------- JSON building

    private static String studentsToJson(List<Student> students) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < students.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(studentToJson(students.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    private static String studentToJson(Student s) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"id\":").append(s.getId()).append(",");
        sb.append("\"name\":\"").append(JsonUtil.escape(s.getName())).append("\",");
        sb.append("\"rollNumber\":\"").append(JsonUtil.escape(s.getRollNumber())).append("\",");
        sb.append("\"average\":").append(JsonUtil.num(s.getAverage())).append(",");
        sb.append("\"highest\":").append(JsonUtil.num(s.getHighest())).append(",");
        sb.append("\"lowest\":").append(JsonUtil.num(s.getLowest())).append(",");
        sb.append("\"scores\":[");
        List<ScoreEntry> scores = s.getScores();
        for (int i = 0; i < scores.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(scoreToJson(scores.get(i)));
        }
        sb.append("]");
        sb.append("}");
        return sb.toString();
    }

    private static String scoreToJson(ScoreEntry e) {
        return "{\"id\":" + e.getId() +
                ",\"studentId\":" + e.getStudentId() +
                ",\"subject\":\"" + JsonUtil.escape(e.getSubject()) + "\"" +
                ",\"score\":" + JsonUtil.num(e.getScore()) +
                "}";
    }

    // ---------------------------------------------------------------- static files

    private static void serveStaticFile(HttpExchange exchange, String path) throws IOException {
        if (path.equals("/")) {
            path = "/index.html";
        }
        // Basic traversal guard - keep requests inside FRONTEND_DIR.
        if (path.contains("..")) {
            sendJson(exchange, 400, "{\"error\":\"Invalid path\"}");
            return;
        }
        Path filePath = Path.of(FRONTEND_DIR, path);
        if (!Files.exists(filePath) || Files.isDirectory(filePath)) {
            sendText(exchange, 404, "404 - Not found: " + path);
            return;
        }
        String contentType = guessContentType(path);
        byte[] bytes = Files.readAllBytes(filePath);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String guessContentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=UTF-8";
        if (path.endsWith(".css")) return "text/css; charset=UTF-8";
        if (path.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    // ---------------------------------------------------------------- helpers

    private static void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendText(HttpExchange exchange, int statusCode, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
