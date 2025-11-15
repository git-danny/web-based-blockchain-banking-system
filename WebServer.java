import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.text.SimpleDateFormat;

public class WebServer {
    private static ClientManager clientManager;
    private static Map<String, Map<String, Object>> sessions = new ConcurrentHashMap<>();
    private static final int PORT = 8081;
    private static final String WEB_DIR = "web";
    
    public static void main(String[] args) throws Exception {
        System.out.println("🚀 Starting PBFT Bank Web Server...");
        
        // Check if web directory exists
        File webDir = new File(WEB_DIR);
        if (!webDir.exists() || !webDir.isDirectory()) {
            System.err.println("❌ CRITICAL: 'web' directory not found!");
            System.err.println("📍 Please create a 'web' folder with index.html, style.css, and app.js");
            System.exit(1);
        }
        
        System.out.println("✅ Web directory found: " + webDir.getAbsolutePath());
        
        // Initialize systems
        Database.initialize();
        initializePBFT();
        
        // Create HTTP server
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        
        // Configure routes
        server.createContext("/", new StaticFileHandler());
        server.createContext("/api/login", new LoginHandler());
        server.createContext("/api/transfer", new TransferHandler());
        server.createContext("/api/balance", new BalanceHandler());
        server.createContext("/api/transactions", new TransactionsHandler());
        server.createContext("/api/logout", new LogoutHandler());
        server.createContext("/api/transaction-status", new TransactionStatusHandler()); // NEW: Transaction status endpoint
        
        // Admin routes
        server.createContext("/api/admin/users", new AdminUsersHandler());
        server.createContext("/api/admin/transactions", new AdminTransactionsHandler());
        server.createContext("/api/admin/statistics", new AdminStatisticsHandler());
        server.createContext("/api/admin/create-user", new AdminCreateUserHandler());
        server.createContext("/api/admin/delete-user", new AdminDeleteUserHandler());
        
        server.setExecutor(null);
        server.start();
        
        System.out.println("==========================================");
        System.out.println("✅ WEB SERVER STARTED SUCCESSFULLY!");
        System.out.println("📍 URL: http://localhost:" + PORT);
        System.out.println("📁 Serving from: " + new File(WEB_DIR).getAbsolutePath());
        System.out.println("👤 Demo: alice/password, bob/password, charlie/password");
        System.out.println("🔧 Admin: admin/admin123");
        System.out.println("==========================================");
    }
    
    // Base handler with CORS support
    static abstract class BaseHandler implements HttpHandler {
        protected void addCorsHeaders(HttpExchange exchange) {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
        }
        
        protected void handleOptions(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            exchange.sendResponseHeaders(200, -1);
        }
    }
    
    static class StaticFileHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            String path = exchange.getRequestURI().getPath();
            System.out.println("📄 Requested: " + path);
            
            if (path.equals("/")) {
                path = "/index.html";
            }
            
            Path filePath = Paths.get(WEB_DIR + path);
            
            if (!Files.exists(filePath) || Files.isDirectory(filePath)) {
                System.out.println("❌ File not found: " + filePath);
                sendResponse(exchange, 404, "File not found: " + path);
                return;
            }
            
            try {
                byte[] fileBytes = Files.readAllBytes(filePath);
                String contentType = getContentType(path);
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(200, fileBytes.length);
                
                OutputStream os = exchange.getResponseBody();
                os.write(fileBytes);
                os.close();
                System.out.println("✅ Served: " + path + " (" + fileBytes.length + " bytes)");
            } catch (IOException e) {
                System.err.println("❌ Error reading file: " + e.getMessage());
                sendResponse(exchange, 500, "Error reading file: " + e.getMessage());
            }
        }
        
        private String getContentType(String path) {
            if (path.endsWith(".css")) return "text/css";
            if (path.endsWith(".js")) return "application/javascript";
            if (path.endsWith(".html")) return "text/html";
            if (path.endsWith(".png")) return "image/png";
            if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
            return "text/plain";
        }
    }
    
    static class LoginHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                String body = new String(exchange.getRequestBody().readAllBytes(), "UTF-8");
                System.out.println("🔐 Login attempt: " + body);
                
                Map<String, String> params = parseFormData(body);
                String username = params.get("username");
                String password = params.get("password");
                
                Map<String, Object> user = Database.authenticateUser(username, password);
                if (user != null) {
                    String sessionId = UUID.randomUUID().toString();
                    sessions.put(sessionId, user);
                    
                    Map<String, Object> response = new HashMap<>();
                    response.put("success", true);
                    response.put("sessionId", sessionId);
                    response.put("user", user);
                    
                    exchange.getResponseHeaders().set("Set-Cookie", "session=" + sessionId + "; Path=/");
                    sendJsonResponse(exchange, 200, response);
                    System.out.println("✅ Login successful for: " + username + " (Role: " + user.get("role") + ")");
                } else {
                    sendJsonResponse(exchange, 401, createResponse(false, "Invalid credentials"));
                    System.out.println("❌ Login failed for: " + username);
                }
            } catch (Exception e) {
                System.err.println("❌ Login error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Server error: " + e.getMessage()));
            }
        }
    }
    
    static class TransferHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null) {
                    sendJsonResponse(exchange, 401, createResponse(false, "Not authenticated"));
                    return;
                }
                
                String body = new String(exchange.getRequestBody().readAllBytes(), "UTF-8");
                Map<String, String> params = parseJson(body);
                
                String fromAccount = Request.getClientIdFromNumber((Integer)user.get("client_id"));
                String toAccount = params.get("toAccount");
                double amount = Double.parseDouble(params.get("amount"));
                String description = params.get("description");
                int clientId = (Integer)user.get("client_id");
                
                System.out.println("💸 Transfer request: " + fromAccount + " -> " + toAccount + " amount: " + amount);
                
                // Validate transfer before proceeding
                if (!Database.validateTransfer(fromAccount, toAccount, amount)) {
                    sendJsonResponse(exchange, 400, createResponse(false, "Transfer failed: Insufficient funds or invalid account"));
                    return;
                }
                
                // Create PBFT request
                Request pbftRequest = Request.createTransfer(fromAccount, toAccount, (int)amount, clientId);
                
                // Log transaction with receipt
                Map<String, Object> logResult = Database.logTransaction(
                    (Integer)user.get("id"), fromAccount, toAccount, amount, "transfer", 
                    pbftRequest.digest, description
                );
                
                // Send to PBFT network
                clientManager.sendRequest(pbftRequest, clientId);
                
                Map<String, Object> response = createResponse(true, "Transfer submitted to PBFT network");
                response.put("transactionId", logResult.get("transactionId"));
                response.put("receiptNumber", logResult.get("receiptNumber"));
                
                sendJsonResponse(exchange, 200, response);
                System.out.println("✅ Transfer submitted successfully");
                
            } catch (Exception e) {
                System.err.println("❌ Transfer error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Transfer failed: " + e.getMessage()));
            }
        }
    }
    
    static class BalanceHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null) {
                    sendJsonResponse(exchange, 401, createResponse(false, "Not authenticated"));
                    return;
                }
                
                int clientId = (Integer)user.get("client_id");
                String account = Request.getClientIdFromNumber(clientId);
                
                System.out.println("💰 Balance query for: " + account);
                
                // Create PBFT request
                Request pbftRequest = Request.createBalanceQuery(account, clientId);
                
                // Log transaction with receipt
                Map<String, Object> logResult = Database.logTransaction(
                    (Integer)user.get("id"), account, null, 0, "balance", 
                    pbftRequest.digest, "Balance inquiry"
                );
                
                // Send to PBFT network
                clientManager.sendRequest(pbftRequest, clientId);
                
                // Get current balance for immediate response
                double currentBalance = Database.getAccountBalance(account);
                
                Map<String, Object> response = createResponse(true, "Balance query submitted to PBFT network");
                response.put("transactionId", logResult.get("transactionId"));
                response.put("receiptNumber", logResult.get("receiptNumber"));
                response.put("account", account);
                response.put("currentBalance", currentBalance); // NEW: Include current balance
                
                sendJsonResponse(exchange, 200, response);
                System.out.println("✅ Balance query submitted");
                
            } catch (Exception e) {
                System.err.println("❌ Balance error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Balance check failed: " + e.getMessage()));
            }
        }
    }
    
    static class TransactionsHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null) {
                    sendJsonResponse(exchange, 401, createResponse(false, "Not authenticated"));
                    return;
                }
                
                List<Map<String, Object>> transactions = Database.getUserTransactions((Integer)user.get("id"));
                Map<String, Object> response = createResponse(true, "");
                response.put("transactions", transactions);
                
                // NEW: Include current balance in response
                if (user.get("client_id") != null) {
                    String account = Request.getClientIdFromNumber((Integer)user.get("client_id"));
                    double currentBalance = Database.getAccountBalance(account);
                    response.put("currentBalance", currentBalance);
                }
                
                sendJsonResponse(exchange, 200, response);
                System.out.println("✅ Sent transactions for user: " + user.get("username"));
                
            } catch (Exception e) {
                System.err.println("❌ Transactions error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Failed to load transactions"));
            }
        }
    }
    
    // NEW: Transaction Status Handler for real-time updates
    static class TransactionStatusHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null) {
                    sendJsonResponse(exchange, 401, createResponse(false, "Not authenticated"));
                    return;
                }
                
                String body = new String(exchange.getRequestBody().readAllBytes(), "UTF-8");
                Map<String, String> params = parseJson(body);
                String receiptNumber = params.get("receiptNumber");
                
                if (receiptNumber == null || receiptNumber.isEmpty()) {
                    sendJsonResponse(exchange, 400, createResponse(false, "Receipt number is required"));
                    return;
                }
                
                // Get transaction status from database
                String status = Database.getTransactionStatus(receiptNumber);
                Map<String, Object> response = createResponse(true, "");
                response.put("status", status);
                response.put("receiptNumber", receiptNumber);
                
                // NEW: Include updated balance if transaction is completed
                if ("completed".equals(status) && user.get("client_id") != null) {
                    String account = Request.getClientIdFromNumber((Integer)user.get("client_id"));
                    double currentBalance = Database.getAccountBalance(account);
                    response.put("currentBalance", currentBalance);
                }
                
                sendJsonResponse(exchange, 200, response);
                System.out.println("✅ Transaction status checked: " + receiptNumber + " = " + status);
                
            } catch (Exception e) {
                System.err.println("❌ Transaction status error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Failed to get transaction status"));
            }
        }
    }
    
    static class LogoutHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            String sessionId = getSessionId(exchange);
            if (sessionId != null) {
                sessions.remove(sessionId);
                System.out.println("✅ User logged out (session: " + sessionId + ")");
            }
            exchange.getResponseHeaders().set("Set-Cookie", "session=; Path=/; Max-Age=0");
            sendJsonResponse(exchange, 200, createResponse(true, "Logged out"));
        }
    }
    
    // ==================== ADMIN HANDLERS ====================
    
    static class AdminUsersHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null || !"admin".equals(user.get("role"))) {
                    sendJsonResponse(exchange, 403, createResponse(false, "Admin access required"));
                    return;
                }
                
                List<Map<String, Object>> users = Database.getAllUsers();
                Map<String, Object> response = createResponse(true, "");
                response.put("users", users);
                sendJsonResponse(exchange, 200, response);
                System.out.println("✅ Admin accessed user list");
                
            } catch (Exception e) {
                System.err.println("❌ Admin users error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Failed to fetch users"));
            }
        }
    }
    
    static class AdminTransactionsHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null || !"admin".equals(user.get("role"))) {
                    sendJsonResponse(exchange, 403, createResponse(false, "Admin access required"));
                    return;
                }
                
                List<Map<String, Object>> transactions = Database.getAllTransactions();
                Map<String, Object> response = createResponse(true, "");
                response.put("transactions", transactions);
                sendJsonResponse(exchange, 200, response);
                System.out.println("✅ Admin accessed all transactions");
                
            } catch (Exception e) {
                System.err.println("❌ Admin transactions error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Failed to fetch transactions"));
            }
        }
    }
    
    static class AdminStatisticsHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null || !"admin".equals(user.get("role"))) {
                    sendJsonResponse(exchange, 403, createResponse(false, "Admin access required"));
                    return;
                }
                
                Map<String, Object> statistics = Database.getSystemStatistics();
                Map<String, Object> response = createResponse(true, "");
                response.put("statistics", statistics);
                sendJsonResponse(exchange, 200, response);
                System.out.println("✅ Admin accessed system statistics");
                
            } catch (Exception e) {
                System.err.println("❌ Admin statistics error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Failed to fetch statistics"));
            }
        }
    }
    
    static class AdminCreateUserHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null || !"admin".equals(user.get("role"))) {
                    sendJsonResponse(exchange, 403, createResponse(false, "Admin access required"));
                    return;
                }
                
                String body = new String(exchange.getRequestBody().readAllBytes(), "UTF-8");
                Map<String, String> params = parseJson(body);
                
                String username = params.get("username");
                String password = params.get("password");
                String role = params.get("role");
                String fullName = params.get("fullName");
                String email = params.get("email");
                int clientId = Integer.parseInt(params.get("clientId"));
                
                Database.createUser(username, password, clientId, role, fullName, email);
                
                sendJsonResponse(exchange, 200, createResponse(true, "User created successfully"));
                System.out.println("✅ Admin created user: " + username);
                
            } catch (Exception e) {
                System.err.println("❌ Admin create user error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Failed to create user"));
            }
        }
    }
    
    static class AdminDeleteUserHandler extends BaseHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCorsHeaders(exchange);
            
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                handleOptions(exchange);
                return;
            }
            
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                Map<String, Object> user = getAuthenticatedUser(exchange);
                if (user == null || !"admin".equals(user.get("role"))) {
                    sendJsonResponse(exchange, 403, createResponse(false, "Admin access required"));
                    return;
                }
                
                String body = new String(exchange.getRequestBody().readAllBytes(), "UTF-8");
                Map<String, String> params = parseJson(body);
                
                int userId = Integer.parseInt(params.get("userId"));
                
                boolean success = Database.deleteUser(userId);
                
                if (success) {
                    sendJsonResponse(exchange, 200, createResponse(true, "User deleted successfully"));
                    System.out.println("✅ Admin deleted user ID: " + userId);
                } else {
                    sendJsonResponse(exchange, 400, createResponse(false, "Failed to delete user"));
                }
                
            } catch (Exception e) {
                System.err.println("❌ Admin delete user error: " + e.getMessage());
                sendJsonResponse(exchange, 500, createResponse(false, "Failed to delete user"));
            }
        }
    }
    
    // ==================== UTILITY METHODS ====================
    
    private static void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.sendResponseHeaders(statusCode, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }
    
    private static void sendJsonResponse(HttpExchange exchange, int statusCode, Map<String, Object> response) throws IOException {
        String json = simpleJsonEncode(response);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        sendResponse(exchange, statusCode, json);
    }
    
    private static String simpleJsonEncode(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (!first) sb.append(",");
            sb.append("\"").append(entry.getKey()).append("\":");
            Object value = entry.getValue();
            if (value instanceof String) {
                sb.append("\"").append(escapeJsonString((String)value)).append("\"");
            } else if (value instanceof Number || value instanceof Boolean) {
                sb.append(value);
            } else if (value instanceof List) {
                sb.append(simpleJsonEncodeArray((List<?>)value));
            } else if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> mapValue = (Map<String, Object>) value;
                sb.append(simpleJsonEncode(mapValue));
            } else if (value == null) {
                sb.append("null");
            } else {
                sb.append("\"").append(String.valueOf(value)).append("\"");
            }
            first = false;
        }
        sb.append("}");
        return sb.toString();
    }
    
    private static String simpleJsonEncodeArray(List<?> list) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        boolean first = true;
        for (Object item : list) {
            if (!first) sb.append(",");
            if (item instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> safeMap = (Map<String, Object>) item;
                sb.append(simpleJsonEncode(safeMap));
            } else if (item instanceof String) {
                sb.append("\"").append(escapeJsonString((String)item)).append("\"");
            } else if (item instanceof Number || item instanceof Boolean) {
                sb.append(item);
            } else if (item == null) {
                sb.append("null");
            } else {
                sb.append("\"").append(String.valueOf(item)).append("\"");
            }
            first = false;
        }
        sb.append("]");
        return sb.toString();
    }
    
    private static String escapeJsonString(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                 .replace("\"", "\\\"")
                 .replace("\n", "\\n")
                 .replace("\r", "\\r")
                 .replace("\t", "\\t");
    }
    
    private static Map<String, Object> createResponse(boolean success, String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", success);
        response.put("message", message);
        return response;
    }
    
    private static Map<String, Object> createResponse(boolean success, String message, String key, Object value) {
        Map<String, Object> response = createResponse(success, message);
        response.put(key, value);
        return response;
    }
    
    private static Map<String, String> parseFormData(String formData) {
        Map<String, String> result = new HashMap<>();
        if (formData == null || formData.isEmpty()) return result;
        
        for (String pair : formData.split("&")) {
            String[] keyValue = pair.split("=");
            if (keyValue.length == 2) {
                try {
                    String key = java.net.URLDecoder.decode(keyValue[0], "UTF-8");
                    String value = java.net.URLDecoder.decode(keyValue[1], "UTF-8");
                    result.put(key, value);
                } catch (UnsupportedEncodingException e) {
                    // Fallback to simple parsing
                    result.put(keyValue[0], keyValue[1]);
                }
            }
        }
        return result;
    }
    
    private static Map<String, String> parseJson(String json) {
        Map<String, String> result = new HashMap<>();
        try {
            json = json.trim();
            if (json.startsWith("{") && json.endsWith("}")) {
                json = json.substring(1, json.length() - 1);
                String[] pairs = json.split(",");
                for (String pair : pairs) {
                    String[] keyValue = pair.split(":", 2);
                    if (keyValue.length == 2) {
                        String key = keyValue[0].trim().replaceAll("^\"|\"$", "");
                        String value = keyValue[1].trim().replaceAll("^\"|\"$", "");
                        result.put(key, value);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("❌ JSON parsing error: " + e.getMessage());
        }
        return result;
    }
    
    private static String getSessionId(HttpExchange exchange) {
        String cookie = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookie != null) {
            for (String part : cookie.split(";")) {
                if (part.trim().startsWith("session=")) {
                    return part.trim().substring(8);
                }
            }
        }
        return null;
    }
    
    private static Map<String, Object> getAuthenticatedUser(HttpExchange exchange) {
        String sessionId = getSessionId(exchange);
        return sessionId != null ? sessions.get(sessionId) : null;
    }
    
    private static void initializePBFT() throws Exception {
        System.out.println("🔑 Initializing PBFT network...");
        Config.initKeys();
        for (int i = 0; i < Config.N; i++) Config.live.add(i);
        
        // Start replicas in background with longer delays
        for (int i = 0; i < Config.N; i++) {
            Replica replica = new Replica(i);
            replica.start();
            Thread.sleep(500); // Increased delay to avoid port conflicts
        }
        
        // Start client manager
        clientManager = new ClientManager();
        Thread.sleep(5000); // Increased delay for system stabilization
        
        System.out.println("✅ PBFT network initialized successfully");
    }
}