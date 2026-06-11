package codex2;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

public class CodexWebApp {
    private static final int START_PORT = 8080;
    private static final String SESSION_COOKIE = "CODEX2_SESSION";
    private static final Map<String, WebSession> SESSIONS = new ConcurrentHashMap<>();
    private static final UserModule USER_MODULE = new UserModule();

    public static void main(String[] args) {
        try {
            ensureSchema();

            HttpServer server = createServer();
            server.createContext("/", CodexWebApp::handleRequest);
            server.setExecutor(Executors.newCachedThreadPool());
            server.start();

            String url = "http://localhost:" + server.getAddress().getPort() + "/";
            System.out.println("Codex2.0 web app started: " + url);

            openBrowser(url);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static HttpServer createServer() throws IOException {
        IOException lastError = null;

        for (int port = START_PORT; port <= START_PORT + 10; port++) {
            try {
                return HttpServer.create(new InetSocketAddress(port), 0);
            } catch (IOException e) {
                lastError = e;
            }
        }

        throw lastError == null ? new IOException("No available port found.") : lastError;
    }

    private static void handleRequest(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            if (path.equals("/") && method.equals("GET")) {
                redirect(exchange, currentSession(exchange) == null ? "/login" : "/dashboard");
                return;
            }

            if (path.equals("/login") && method.equals("GET")) {
                sendHtml(exchange, loginPage(""));
                return;
            }

            if (path.equals("/login") && method.equals("POST")) {
                handleLogin(exchange);
                return;
            }

            if (path.equals("/register") && method.equals("POST")) {
                handleRegister(exchange);
                return;
            }

            if (path.equals("/logout")) {
                handleLogout(exchange);
                return;
            }

            if (path.equals("/dashboard") && method.equals("GET")) {
                WebSession session = requireSession(exchange);

                if (session == null) {
                    return;
                }

                sendHtml(exchange, dashboardPage(session));
                return;
            }

            if (path.equals("/api/quick") && method.equals("GET")) {
                WebSession session = requireSession(exchange);

                if (session == null) {
                    return;
                }

                sendJson(exchange, quickJson(session));
                return;
            }

            if (path.equals("/api/command") && method.equals("POST")) {
                WebSession session = requireSession(exchange);

                if (session == null) {
                    return;
                }

                handleCommand(exchange, session);
                return;
            }

            if (path.equals("/api/voice-upload") && method.equals("POST")) {
                WebSession session = requireSession(exchange);

                if (session == null) {
                    return;
                }

                handleVoiceUpload(exchange, session);
                return;
            }

            sendText(exchange, 404, "Not found");
        } catch (Exception e) {
            sendText(exchange, 500, "Server error: " + e.getMessage());
        }
    }

    private static void handleLogin(HttpExchange exchange) throws Exception {
        Map<String, String> form = readForm(exchange);
        String username = form.getOrDefault("username", "").trim();
        String password = form.getOrDefault("password", "");

        UserSession user = USER_MODULE.loginUser(username, password);

        if (user == null) {
            sendHtml(exchange, loginPage("Invalid username or password. If this username exists, enter the password you want and click Register once to reset it."));
            return;
        }

        createSessionAndRedirect(exchange, user);
    }

    private static void handleRegister(HttpExchange exchange) throws Exception {
        Map<String, String> form = readForm(exchange);
        String username = form.getOrDefault("username", "").trim();
        String password = form.getOrDefault("password", "");

        if (username.isBlank() || password.isBlank()) {
            sendHtml(exchange, loginPage("Username and password are required."));
            return;
        }

        String result = USER_MODULE.registerUser(username, password);
        UserSession user = USER_MODULE.loginUser(username, password);

        if (user == null) {
            sendHtml(exchange, loginPage(result + " Login still failed, so check the users table."));
            return;
        }

        createSessionAndRedirect(exchange, user);
    }

    private static void handleLogout(HttpExchange exchange) throws IOException {
        String token = sessionToken(exchange);

        if (token != null) {
            SESSIONS.remove(token);
        }

        exchange.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=deleted; Path=/; Max-Age=0");
        redirect(exchange, "/login");
    }

    private static void handleCommand(HttpExchange exchange, WebSession session) throws Exception {
        Map<String, String> form = readForm(exchange);
        String command = form.getOrDefault("command", "").trim();

        if (command.isBlank()) {
            sendJson(exchange, "{\"output\":\"Type a command first.\",\"notes\":[],\"files\":[],\"calc\":\"\",\"clear\":false}");
            return;
        }

        String output = session.core.handle(command);
        boolean clear = "__CLEAR__".equals(output);
        String lowerCommand = command.toLowerCase();
        String calc = "";

        if (isCalculatorLike(lowerCommand, output) && !clear) {
            calc = output;
        }

        String json = "{"
                + "\"output\":\"" + jsonEscape(clear ? "" : output) + "\","
                + "\"notes\":" + jsonArray(session.core.getNoteQuickView()) + ","
                + "\"files\":" + jsonArray(session.core.getFileQuickView()) + ","
                + "\"calc\":\"" + jsonEscape(calc) + "\","
                + "\"clear\":" + clear
                + "}";

        sendJson(exchange, json);
    }

    private static void handleVoiceUpload(HttpExchange exchange, WebSession session) throws Exception {
        byte[] audioBytes = exchange.getRequestBody().readAllBytes();

        if (audioBytes.length < 512) {
            sendJson(exchange, commandJson(session, "", "No voice audio was received.", false));
            return;
        }

        Path audioPath = Files.createTempFile("codex2_browser_voice_", ".wav");

        try {
            Files.write(audioPath, audioBytes);
            String voiceResult = new VoiceModule().processUploadedAudio(audioPath.toFile());

            if (!voiceResult.startsWith("VOICE_COMMAND:")) {
                sendJson(exchange, commandJson(session, "", voiceResult.replace("VOICE_INFO:", "[VOICE] "), false));
                return;
            }

            String command = extractVoiceValue(voiceResult, "VOICE_COMMAND:");
            String rawVoice = extractVoiceValue(voiceResult, "RAW_VOICE:");

            if (command.isBlank()) {
                sendJson(exchange, commandJson(session, "", "[VOICE] I heard: " + rawVoice + "\n[VOICE] Could not convert it into a command.", false));
                return;
            }

            String commandOutput = session.core.handle(command);
            boolean clear = "__CLEAR__".equals(commandOutput);
            String output = "[VOICE] Heard: " + rawVoice
                    + "\n[VOICE] Command: " + command
                    + (clear ? "" : "\n" + commandOutput);

            sendJson(exchange, commandJson(session, command, output, clear));
        } finally {
            Files.deleteIfExists(audioPath);
        }
    }

    private static String commandJson(WebSession session, String command, String output, boolean clear) {
        String lowerCommand = command == null ? "" : command.toLowerCase();
        String calc = "";

        if (isCalculatorLike(lowerCommand, output) && !clear) {
            calc = output;
        }

        return "{"
                + "\"output\":\"" + jsonEscape(clear ? "" : output) + "\","
                + "\"notes\":" + jsonArray(session.core.getNoteQuickView()) + ","
                + "\"files\":" + jsonArray(session.core.getFileQuickView()) + ","
                + "\"calc\":\"" + jsonEscape(calc) + "\","
                + "\"clear\":" + clear
                + "}";
    }

    private static String extractVoiceValue(String voiceResult, String key) {
        int start = voiceResult.indexOf(key);

        if (start < 0) {
            return "";
        }

        start += key.length();
        int end = voiceResult.indexOf('\n', start);

        if (end < 0) {
            end = voiceResult.length();
        }

        return voiceResult.substring(start, end).trim();
    }

    private static void createSessionAndRedirect(HttpExchange exchange, UserSession user) throws IOException {
        String token = UUID.randomUUID().toString();
        SESSIONS.put(token, new WebSession(user, new AssistantCore(user)));

        exchange.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Lax");
        redirect(exchange, "/dashboard");
    }

    private static WebSession requireSession(HttpExchange exchange) throws IOException {
        WebSession session = currentSession(exchange);

        if (session == null) {
            redirect(exchange, "/login");
            return null;
        }

        return session;
    }

    private static WebSession currentSession(HttpExchange exchange) {
        String token = sessionToken(exchange);
        return token == null ? null : SESSIONS.get(token);
    }

    private static String sessionToken(HttpExchange exchange) {
        List<String> cookies = exchange.getRequestHeaders().get("Cookie");

        if (cookies == null) {
            return null;
        }

        for (String cookieHeader : cookies) {
            String[] cookiesInHeader = cookieHeader.split(";");

            for (String cookie : cookiesInHeader) {
                String[] parts = cookie.trim().split("=", 2);

                if (parts.length == 2 && parts[0].equals(SESSION_COOKIE)) {
                    return parts[1];
                }
            }
        }

        return null;
    }

    private static Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> form = new LinkedHashMap<>();

        if (body.isBlank()) {
            return form;
        }

        String[] pairs = body.split("&");

        for (String pair : pairs) {
            String[] parts = pair.split("=", 2);
            String key = urlDecode(parts[0]);
            String value = parts.length > 1 ? urlDecode(parts[1]) : "";
            form.put(key, value);
        }

        return form;
    }

    private static String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static void sendHtml(HttpExchange exchange, String html) throws IOException {
        sendBytes(exchange, 200, "text/html; charset=UTF-8", html.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendJson(HttpExchange exchange, String json) throws IOException {
        sendBytes(exchange, 200, "application/json; charset=UTF-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendText(HttpExchange exchange, int status, String text) throws IOException {
        sendBytes(exchange, status, "text/plain; charset=UTF-8", text.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendBytes(HttpExchange exchange, int status, String contentType, byte[] bytes) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(302, -1);
        exchange.close();
    }

    private static String loginPage(String message) {
        String alert = message == null || message.isBlank()
                ? ""
                : "<div class=\"alert\">" + htmlEscape(message) + "</div>";

        return """
                <!doctype html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Codex2.0 Login</title>
                    <style>
                        * { box-sizing: border-box; }
                        body {
                            margin: 0;
                            min-height: 100vh;
                            display: grid;
                            place-items: center;
                            font-family: Segoe UI, Arial, sans-serif;
                            background: #0b121b;
                            color: #eef7fb;
                        }
                        .login {
                            width: min(520px, calc(100vw - 32px));
                            background: #f4f7fb;
                            color: #172331;
                            border: 1px solid #d5dde7;
                            padding: 34px 38px 30px;
                            box-shadow: 0 24px 80px rgba(0,0,0,.36);
                        }
                        h1 {
                            margin: 0 0 28px;
                            font-size: 30px;
                            line-height: 1.15;
                            text-align: center;
                            color: #1d2d3e;
                        }
                        label {
                            display: block;
                            margin: 16px 0 8px;
                            font-weight: 700;
                            font-size: 16px;
                        }
                        input {
                            width: 100%;
                            height: 46px;
                            padding: 8px 12px;
                            font: 18px Segoe UI, Arial, sans-serif;
                            color: #111827;
                            background: #ffffff;
                            border: 1px solid #8ea1b6;
                            outline: none;
                        }
                        input:focus {
                            border-color: #00e5e5;
                            box-shadow: 0 0 0 3px rgba(0,229,229,.18);
                        }
                        .buttons {
                            display: grid;
                            grid-template-columns: 1fr 1fr;
                            gap: 16px;
                            margin-top: 28px;
                        }
                        button {
                            height: 46px;
                            border: 1px solid #7d92a8;
                            background: linear-gradient(#ffffff, #dceaf6);
                            color: #142233;
                            font: 700 17px Segoe UI, Arial, sans-serif;
                            cursor: pointer;
                        }
                        .alert {
                            margin-bottom: 18px;
                            padding: 12px 14px;
                            border-left: 4px solid #00dede;
                            background: #e9fbfb;
                            color: #13212d;
                            line-height: 1.35;
                        }
                    </style>
                </head>
                <body>
                    <form class="login" method="post">
                        <h1>Codex2.0 User Login</h1>
                """ + alert + """
                        <label for="username">Username</label>
                        <input id="username" name="username" autocomplete="username" required>

                        <label for="password">Password</label>
                        <input id="password" name="password" type="password" autocomplete="current-password" required>

                        <div class="buttons">
                            <button formaction="/login">Login</button>
                            <button formaction="/register">Register</button>
                        </div>
                    </form>
                </body>
                </html>
                """;
    }

    private static String dashboardPage(WebSession session) {
        return """
                <!doctype html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Codex2.0 Assistant</title>
                    <style>
                        * { box-sizing: border-box; }
                        body {
                            margin: 0;
                            min-height: 100vh;
                            background: #08111a;
                            color: #eaf5fb;
                            font-family: Segoe UI, Arial, sans-serif;
                        }
                        .app {
                            min-height: 100vh;
                            display: grid;
                            grid-template-columns: 248px minmax(300px, 330px) minmax(420px, 1fr) 280px;
                            gap: 18px;
                            padding: 18px;
                        }
                        .sidebar, .panel, .card {
                            background: #142331;
                            border: 1px solid #294052;
                        }
                        .sidebar {
                            display: flex;
                            flex-direction: column;
                            padding: 18px 14px;
                            gap: 8px;
                        }
                        .side-btn {
                            width: 100%;
                            height: 52px;
                            display: flex;
                            align-items: center;
                            gap: 12px;
                            padding: 0 14px;
                            border: 0;
                            background: transparent;
                            color: #eaf5fb;
                            font-weight: 800;
                            text-align: left;
                            cursor: pointer;
                        }
                        .side-icon {
                            width: 28px;
                            display: inline-grid;
                            place-items: center;
                            color: #29fff4;
                            font-size: 14px;
                        }
                        .side-label {
                            font-size: 15px;
                            letter-spacing: .02em;
                        }
                        .side-btn:hover, .side-btn.active {
                            background: #5d7383;
                            color: #29fff4;
                        }
                        .sidebar-toggle {
                            width: 100%;
                            height: 42px;
                            border: 0;
                            background: transparent;
                            color: #ffffff;
                            font: 800 26px Segoe UI, Arial, sans-serif;
                            text-align: left;
                            padding: 0 14px;
                            cursor: pointer;
                        }
                        .sidebar-toggle:hover {
                            color: #29fff4;
                            background: #1b3041;
                        }
                        .app.sidebar-collapsed {
                            grid-template-columns: 96px minmax(300px, 330px) minmax(420px, 1fr) 280px;
                        }
                        .app.sidebar-collapsed .sidebar {
                            padding: 18px 10px;
                        }
                        .app.sidebar-collapsed .side-btn {
                            justify-content: center;
                            padding: 0;
                        }
                        .app.sidebar-collapsed .side-icon {
                            width: auto;
                        }
                        .app.sidebar-collapsed .side-label,
                        .app.sidebar-collapsed .user {
                            display: none;
                        }
                        .app.sidebar-collapsed .sidebar-toggle {
                            text-align: center;
                            padding: 0;
                        }
                        .user {
                            margin-top: auto;
                            width: 100%;
                            padding: 14px 12px 4px;
                            color: #d6e5ef;
                            font-size: 13px;
                            border-top: 1px solid #294052;
                        }
                        .user strong {
                            display: block;
                            color: #ffffff;
                            font-size: 14px;
                            margin-top: 4px;
                            overflow: hidden;
                            text-overflow: ellipsis;
                            white-space: nowrap;
                        }
                        .left {
                            display: grid;
                            grid-template-rows: 290px 1fr 1fr;
                            gap: 16px;
                        }
                        .brand {
                            display: grid;
                            place-items: center;
                            background: #043d46;
                            border-color: #00e7e7;
                        }
                        .brand strong {
                            color: #29fff4;
                            font-size: 38px;
                            letter-spacing: 0;
                        }
                        .card h2, .panel h2 {
                            margin: 0;
                            padding: 14px 16px;
                            background: #2b4052;
                            font-size: 18px;
                            line-height: 1.2;
                        }
                        .topline {
                            display: flex;
                            align-items: center;
                            justify-content: space-between;
                            gap: 12px;
                            background: #2b4052;
                            padding: 12px 16px;
                        }
                        .topline h2 {
                            padding: 0;
                            background: transparent;
                        }
                        .chip {
                            border: 1px solid #446174;
                            color: #29fff4;
                            background: #172838;
                            padding: 6px 10px;
                            font-size: 12px;
                            font-weight: 700;
                        }
                        .quick {
                            min-height: 0;
                            display: grid;
                            grid-template-rows: auto 1fr;
                        }
                        .list {
                            margin: 0;
                            padding: 14px 16px;
                            list-style: none;
                            overflow: auto;
                        }
                        .list li {
                            padding: 10px 0;
                            border-bottom: 1px solid #2d4355;
                            line-height: 1.3;
                        }
                        .center {
                            display: grid;
                            grid-template-rows: 1fr 72px;
                            gap: 16px;
                            min-width: 0;
                        }
                        .log {
                            min-height: 0;
                            display: grid;
                            grid-template-rows: auto 1fr;
                        }
                        #logArea {
                            margin: 0;
                            padding: 18px;
                            overflow: auto;
                            white-space: pre-wrap;
                            overflow-wrap: anywhere;
                            background: #0e1923;
                            color: #ffffff;
                            font: 16px Consolas, monospace;
                        }
                        .command {
                            display: grid;
                            grid-template-columns: 1fr 88px;
                            gap: 12px;
                            align-items: center;
                            border: 2px solid #00e7e7;
                            padding: 12px;
                            background: #142331;
                        }
                        #commandInput {
                            min-width: 0;
                            height: 44px;
                            border: 0;
                            outline: none;
                            padding: 8px 12px;
                            background: #172b3a;
                            color: #eaf5fb;
                            font-size: 16px;
                        }
                        .send {
                            height: 44px;
                            border: 1px solid #5d7383;
                            background: #1a2d3c;
                            color: #29fff4;
                            font-weight: 800;
                            cursor: pointer;
                        }
                        .right {
                            display: grid;
                            grid-template-rows: 238px 238px 1fr;
                            gap: 16px;
                        }
                        #calcFeed, #voiceStatus {
                            padding: 16px;
                            background: #0e1923;
                            min-height: 0;
                            overflow: auto;
                            font: 15px Consolas, monospace;
                        }
                        #voiceStatus {
                            display: grid;
                            place-items: center;
                            font: 800 17px Segoe UI, Arial, sans-serif;
                        }
                        .right-actions {
                            display: grid;
                            gap: 10px;
                            align-self: end;
                        }
                        .right-actions button, .logout {
                            height: 38px;
                            border: 1px solid #5d7383;
                            background: #182a38;
                            color: #29fff4;
                            font-weight: 800;
                            cursor: pointer;
                        }
                        .logout {
                            display: grid;
                            place-items: center;
                            text-decoration: none;
                        }
                        @media (max-width: 1100px) {
                            .app {
                                grid-template-columns: 1fr;
                            }
                            .left, .right {
                                grid-column: 1;
                            }
                            .center {
                                grid-column: 1;
                                min-height: 560px;
                            }
                            .sidebar {
                                grid-row: auto;
                            }
                        }
                    </style>
                </head>
                <body>
                    <main class="app">
                        <nav class="sidebar">
                            <button class="sidebar-toggle" id="sidebarToggle" type="button" aria-label="Collapse sidebar">&lt;</button>
                            <button class="side-btn active" id="dashboardButton" type="button"><span class="side-icon">D</span><span class="side-label">DASHBOARD</span></button>
                            <button class="side-btn" data-command="menu"><span class="side-icon">M</span><span class="side-label">MENU</span></button>
                            <button class="side-btn" data-command="notes"><span class="side-icon">N</span><span class="side-label">NOTES</span></button>
                            <button class="side-btn" data-command="reminders"><span class="side-icon">R</span><span class="side-label">REMINDERS</span></button>
                            <button class="side-btn" data-command="calculator"><span class="side-icon">C</span><span class="side-label">CALCULATOR</span></button>
                            <button class="side-btn" data-command="files"><span class="side-icon">F</span><span class="side-label">FILES</span></button>
                            <button class="side-btn" data-command="search advanced java dbms project"><span class="side-icon">S</span><span class="side-label">SEARCH</span></button>
                            <button class="side-btn" id="navVoiceButton" type="button"><span class="side-icon">V</span><span class="side-label">VOICE</span></button>
                            <div class="user">SIGNED IN<strong>""" + htmlEscape(session.user.getUsername()) + """
                            </strong>
                            </div>
                        </nav>

                        <section class="left">
                            <div class="card brand"><strong>CODEX 2.0</strong></div>
                            <div class="card quick">
                                <h2>NOTES QUICK VIEW</h2>
                                <ul class="list" id="notesList"></ul>
                            </div>
                            <div class="card quick">
                                <h2>FILES QUICK VIEW</h2>
                                <ul class="list" id="filesList"></ul>
                            </div>
                        </section>

                        <section class="center">
                            <div class="panel log">
                                <div class="topline">
                                    <h2>CODEX 2.0 SYSTEM LOG</h2>
                                    <span class="chip">WEB APP MODE</span>
                                </div>
                                <pre id="logArea">[SYSTEM] Codex2.0 web interface loaded. Type menu for commands.
                                </pre>
                            </div>
                            <form class="command" id="commandForm">
                                <input id="commandInput" autocomplete="off" placeholder="[note / remind / calc / file / search] >>">
                                <button class="send">SEND</button>
                            </form>
                        </section>

                        <section class="right">
                            <div class="card quick">
                                <h2>CALCULATOR FEED</h2>
                                <div id="calcFeed">Enter calc expression</div>
                            </div>
                            <div class="card quick">
                                <h2>VOICE STATUS</h2>
                                <div id="voiceStatus">VOICE: IDLE</div>
                            </div>
                            <div class="right-actions">
                                <button id="voiceButton">VOICE</button>
                                <button id="copyButton">COPY LOG</button>
                                <button id="clearButton">CLEAR</button>
                                <a class="logout" href="/logout">LOGOUT</a>
                            </div>
                        </section>
                    </main>

                    <script>
                        const logArea = document.getElementById('logArea');
                        const input = document.getElementById('commandInput');
                        const notesList = document.getElementById('notesList');
                        const filesList = document.getElementById('filesList');
                        const calcFeed = document.getElementById('calcFeed');
                        const voiceStatus = document.getElementById('voiceStatus');
                        const appShell = document.querySelector('.app');
                        const sidebarToggle = document.getElementById('sidebarToggle');

                        function appendLog(source, text) {
                            logArea.textContent += `\\n[${source}] ${text}`;
                            logArea.scrollTop = logArea.scrollHeight;
                        }

                        function setVoiceState(text, background, color) {
                            voiceStatus.textContent = text;
                            voiceStatus.style.background = background;
                            voiceStatus.style.color = color;
                        }

                        function setVoiceIdle() {
                            setVoiceState('VOICE: IDLE', '#0e1923', '#eaf5fb');
                        }

                        function renderList(element, items, emptyText) {
                            element.innerHTML = '';
                            if (!items || items.length === 0) {
                                const li = document.createElement('li');
                                li.textContent = emptyText;
                                element.appendChild(li);
                                return;
                            }
                            for (const item of items) {
                                const li = document.createElement('li');
                                li.textContent = item;
                                element.appendChild(li);
                            }
                        }

                        async function refreshQuick() {
                            const res = await fetch('/api/quick');
                            const data = await res.json();
                            renderList(notesList, data.notes, 'No notes yet.');
                            renderList(filesList, data.files, 'No files yet.');
                        }

                        function applyCommandResponse(data) {
                            if (data.clear) {
                                logArea.textContent = '';
                            } else {
                                appendLog('SYSTEM', data.output);
                            }

                            renderList(notesList, data.notes, 'No notes yet.');
                            renderList(filesList, data.files, 'No files yet.');

                            if (data.calc) {
                                calcFeed.textContent += `\\n${data.calc}`;
                                calcFeed.scrollTop = calcFeed.scrollHeight;
                            }
                        }

                        async function runCommand(command) {
                            if (!command.trim()) return;

                            if (command.toLowerCase() === 'voice') {
                                startBrowserVoice();
                                return;
                            }

                            appendLog('COMMAND', `User entered: "${command}"`);

                            const res = await fetch('/api/command', {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                                body: new URLSearchParams({ command })
                            });

                            const data = await res.json();
                            applyCommandResponse(data);
                            setVoiceIdle();
                        }

                        async function startBrowserVoice() {
                            if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
                                appendLog('VOICE', 'Browser microphone recording is not available here. Open the web app in Chrome or Edge and allow microphone access.');
                                return;
                            }

                            input.value = '';
                            appendLog('VOICE', 'Recording from browser microphone for 6 seconds...');
                            setVoiceState('VOICE: RECORDING...', '#ffd166', '#101820');

                            try {
                                const wavBlob = await recordBrowserWav(6000);
                                setVoiceState('VOICE: TRANSCRIBING...', '#29fff4', '#101820');

                                const res = await fetch('/api/voice-upload', {
                                    method: 'POST',
                                    headers: { 'Content-Type': 'audio/wav' },
                                    body: wavBlob
                                });

                                const data = await res.json();
                                applyCommandResponse(data);
                            } catch (error) {
                                appendLog('VOICE', `Browser microphone failed: ${error.message}. Allow microphone permission and use Chrome or Edge if needed.`);
                            } finally {
                                setVoiceIdle();
                            }
                        }

                        async function recordBrowserWav(durationMs) {
                            const stream = await navigator.mediaDevices.getUserMedia({
                                audio: {
                                    echoCancellation: true,
                                    noiseSuppression: true,
                                    autoGainControl: true
                                }
                            });

                            const AudioContextClass = window.AudioContext || window.webkitAudioContext;

                            if (!AudioContextClass) {
                                stream.getTracks().forEach(track => track.stop());
                                throw new Error('AudioContext is not supported in this browser.');
                            }

                            const audioContext = new AudioContextClass();
                            const sampleRate = audioContext.sampleRate;
                            const source = audioContext.createMediaStreamSource(stream);
                            const processor = audioContext.createScriptProcessor(4096, 1, 1);
                            const silence = audioContext.createGain();
                            const chunks = [];

                            silence.gain.value = 0;

                            processor.onaudioprocess = event => {
                                chunks.push(new Float32Array(event.inputBuffer.getChannelData(0)));
                            };

                            source.connect(processor);
                            processor.connect(silence);
                            silence.connect(audioContext.destination);

                            await new Promise(resolve => setTimeout(resolve, durationMs));

                            processor.disconnect();
                            source.disconnect();
                            silence.disconnect();
                            stream.getTracks().forEach(track => track.stop());
                            await audioContext.close();

                            return encodeWav(flattenFloat32(chunks), sampleRate);
                        }

                        function flattenFloat32(chunks) {
                            const length = chunks.reduce((total, chunk) => total + chunk.length, 0);
                            const result = new Float32Array(length);
                            let offset = 0;

                            for (const chunk of chunks) {
                                result.set(chunk, offset);
                                offset += chunk.length;
                            }

                            return result;
                        }

                        function encodeWav(samples, sampleRate) {
                            const bytesPerSample = 2;
                            const buffer = new ArrayBuffer(44 + samples.length * bytesPerSample);
                            const view = new DataView(buffer);

                            function writeString(offset, value) {
                                for (let i = 0; i < value.length; i++) {
                                    view.setUint8(offset + i, value.charCodeAt(i));
                                }
                            }

                            writeString(0, 'RIFF');
                            view.setUint32(4, 36 + samples.length * bytesPerSample, true);
                            writeString(8, 'WAVE');
                            writeString(12, 'fmt ');
                            view.setUint32(16, 16, true);
                            view.setUint16(20, 1, true);
                            view.setUint16(22, 1, true);
                            view.setUint32(24, sampleRate, true);
                            view.setUint32(28, sampleRate * bytesPerSample, true);
                            view.setUint16(32, bytesPerSample, true);
                            view.setUint16(34, 16, true);
                            writeString(36, 'data');
                            view.setUint32(40, samples.length * bytesPerSample, true);

                            let offset = 44;

                            for (const sample of samples) {
                                const clamped = Math.max(-1, Math.min(1, sample));
                                view.setInt16(offset, clamped < 0 ? clamped * 0x8000 : clamped * 0x7fff, true);
                                offset += bytesPerSample;
                            }

                            return new Blob([view], { type: 'audio/wav' });
                        }

                        document.getElementById('commandForm').addEventListener('submit', event => {
                            event.preventDefault();
                            const command = input.value.trim();
                            input.value = '';
                            runCommand(command);
                        });

                        document.querySelectorAll('[data-command]').forEach(button => {
                            button.addEventListener('click', () => runCommand(button.dataset.command));
                        });

                        document.getElementById('dashboardButton').addEventListener('click', () => {
                            refreshQuick();
                            input.focus();
                        });
                        sidebarToggle.addEventListener('click', () => {
                            appShell.classList.toggle('sidebar-collapsed');
                            sidebarToggle.textContent = appShell.classList.contains('sidebar-collapsed') ? '>' : '<';
                        });
                        document.getElementById('voiceButton').addEventListener('click', startBrowserVoice);
                        document.getElementById('navVoiceButton').addEventListener('click', startBrowserVoice);
                        document.getElementById('copyButton').addEventListener('click', () => navigator.clipboard.writeText(logArea.textContent));
                        document.getElementById('clearButton').addEventListener('click', () => runCommand('clear'));

                        refreshQuick();
                        input.focus();
                    </script>
                </body>
                </html>
                """;
    }

    private static String quickJson(WebSession session) {
        return "{"
                + "\"notes\":" + jsonArray(session.core.getNoteQuickView()) + ","
                + "\"files\":" + jsonArray(session.core.getFileQuickView())
                + "}";
    }

    private static boolean isCalculatorLike(String command, String output) {
        return command.startsWith("calc ")
                || command.startsWith("calculate ")
                || command.startsWith("compute ")
                || command.startsWith("what is ")
                || command.startsWith("solve ")
                || output.matches("(?s).*\\d+(\\.\\d+)?\\s*=\\s*-?\\d+(\\.\\d+)?.*");
    }

    private static String jsonArray(List<String> values) {
        List<String> escaped = new ArrayList<>();

        for (String value : values) {
            escaped.add("\"" + jsonEscape(value) + "\"");
        }

        return "[" + String.join(",", escaped) + "]";
    }

    private static String jsonEscape(String value) {
        if (value == null) {
            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n");
    }

    private static String htmlEscape(String value) {
        if (value == null) {
            return "";
        }

        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            }
        } catch (Exception ignored) {
        }
    }

    private static void ensureSchema() throws Exception {
        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement()) {

            st.executeUpdate("CREATE TABLE IF NOT EXISTS users ("
                    + "user_id INT PRIMARY KEY AUTO_INCREMENT, "
                    + "username VARCHAR(50) NOT NULL UNIQUE, "
                    + "password_hash VARCHAR(256), "
                    + "role VARCHAR(30) DEFAULT 'USER', "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ")");

            if (!columnExists(con, "users", "password_hash")) {
                st.executeUpdate("ALTER TABLE users ADD COLUMN password_hash VARCHAR(256)");
            }

            if (!columnExists(con, "users", "role")) {
                st.executeUpdate("ALTER TABLE users ADD COLUMN role VARCHAR(30) DEFAULT 'USER'");
            }

            if (columnExists(con, "users", "password")) {
                try {
                    st.executeUpdate("ALTER TABLE users MODIFY password VARCHAR(100) NULL");
                } catch (Exception ignored) {
                }
            }

            st.executeUpdate("CREATE TABLE IF NOT EXISTS notes ("
                    + "note_id INT PRIMARY KEY AUTO_INCREMENT, "
                    + "user_id INT NOT NULL, "
                    + "content TEXT NOT NULL, "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + "FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                    + ")");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS reminders ("
                    + "reminder_id INT PRIMARY KEY AUTO_INCREMENT, "
                    + "user_id INT NOT NULL, "
                    + "reminder_text TEXT NOT NULL, "
                    + "reminder_time DATETIME, "
                    + "status VARCHAR(20) DEFAULT 'PENDING', "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + "FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                    + ")");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS saved_files ("
                    + "file_id INT PRIMARY KEY AUTO_INCREMENT, "
                    + "user_id INT NOT NULL, "
                    + "file_name VARCHAR(255) NOT NULL, "
                    + "file_path VARCHAR(500) NOT NULL, "
                    + "file_content TEXT, "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + "FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE"
                    + ")");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS activity_logs ("
                    + "log_id INT PRIMARY KEY AUTO_INCREMENT, "
                    + "user_id INT, "
                    + "module_name VARCHAR(100), "
                    + "log_message TEXT, "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + "FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE SET NULL"
                    + ")");
        }
    }

    private static boolean columnExists(Connection con, String tableName, String columnName) throws Exception {
        DatabaseMetaData metaData = con.getMetaData();

        try (ResultSet rs = metaData.getColumns(null, null, tableName, columnName)) {
            if (rs.next()) {
                return true;
            }
        }

        try (ResultSet rs = metaData.getColumns(null, null, tableName.toUpperCase(), columnName.toUpperCase())) {
            return rs.next();
        }
    }

    private static class WebSession {
        private final UserSession user;
        private final AssistantCore core;

        private WebSession(UserSession user, AssistantCore core) {
            this.user = user;
            this.core = core;
        }
    }
}
