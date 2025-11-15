import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class ClientManager extends Thread {
    private ServerSocket serverSocket;
    private Map<String, List<Reply>> clientReplies = new ConcurrentHashMap<>();
    private Map<String, CompletableFuture<String>> pendingRequests = new ConcurrentHashMap<>();
    
    public ClientManager() throws IOException {
        this.serverSocket = new ServerSocket(Config.CLIENT_MANAGER_PORT);
        System.out.println("👂 ClientManager listening on port " + Config.CLIENT_MANAGER_PORT);
        this.start();
    }
    
    public void sendRequest(Request request, int clientId) {
        try {
            // Send request to all replicas
            for (int i = 0; i < Config.N; i++) {
                if (Config.live.contains(i)) {
                    sendToReplica(request, i);
                }
            }
            
            // Set up response tracking
            String requestKey = request.digest;
            clientReplies.put(requestKey, new ArrayList<>());
            
            // Set timeout for response
            CompletableFuture<String> future = new CompletableFuture<>();
            pendingRequests.put(requestKey, future);
            
            // Timeout handling
            CompletableFuture.runAsync(() -> {
                try {
                    Thread.sleep(Config.REQUEST_TIMEOUT);
                    if (!future.isDone()) {
                        future.complete("TIMEOUT: No consensus reached within " + Config.REQUEST_TIMEOUT + "ms");
                        pendingRequests.remove(requestKey);
                        clientReplies.remove(requestKey);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
            
        } catch (Exception e) {
            System.err.println("❌ Error sending request: " + e.getMessage());
        }
    }
    
    private void sendToReplica(Request request, int replicaId) throws IOException {
        try (Socket socket = new Socket("localhost", Config.getReplicaPort(replicaId));
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            
            out.writeObject(request);
            System.out.println("📤 Sent request to replica " + replicaId + ": " + request);
            
        } catch (IOException e) {
            System.err.println("❌ Failed to send to replica " + replicaId + ": " + e.getMessage());
            Config.live.remove(replicaId);
        }
    }
    
    @Override
    public void run() {
        while (true) {
            try {
                Socket clientSocket = serverSocket.accept();
                new ClientHandler(clientSocket).start();
            } catch (IOException e) {
                System.err.println("❌ ClientManager accept error: " + e.getMessage());
                break;
            }
        }
    }
    
    private class ClientHandler extends Thread {
        private Socket socket;
        
        public ClientHandler(Socket socket) {
            this.socket = socket;
        }
        
        @Override
        public void run() {
            try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
                Reply reply = (Reply) in.readObject();
                System.out.println("📥 Received reply: " + reply);
                
                processReply(reply);
                
            } catch (Exception e) {
                System.err.println("❌ ClientHandler error: " + e.getMessage());
            }
        }
    }
    
    private void processReply(Reply reply) {
        String requestKey = findRequestKeyByClient(reply.clientId);
        if (requestKey == null) {
            System.err.println("❌ No pending request found for client: " + reply.clientId);
            return;
        }
        
        List<Reply> replies = clientReplies.get(requestKey);
        if (replies == null) {
            System.err.println("❌ No reply list found for request: " + requestKey);
            return;
        }
        
        // Verify signature
        try {
            if (!reply.verify(Config.getReplicaPublicKey(reply.replicaId))) {
                System.err.println("❌ Invalid signature in reply from replica " + reply.replicaId);
                return;
            }
        } catch (Exception e) {
            System.err.println("❌ Signature verification failed: " + e.getMessage());
            return;
        }
        
        replies.add(reply);
        System.out.println("📊 Collected " + replies.size() + " replies for request " + requestKey);
        
        // Check if we have enough matching replies (2F + 1)
        if (replies.size() >= 2 * Config.F + 1) {
            if (haveConsensus(replies)) {
                String result = replies.get(0).result; // All should be the same
                CompletableFuture<String> future = pendingRequests.remove(requestKey);
                if (future != null) {
                    future.complete(result);
                    
                    // Update transaction status in database
                    Database.updateTransactionStatus(requestKey, "completed");
                }
                clientReplies.remove(requestKey);
                System.out.println("✅ Consensus reached: " + result);
            }
        }
    }
    
    private String findRequestKeyByClient(String clientId) {
        for (String key : clientReplies.keySet()) {
            // Extract client ID from request key logic
            if (key.contains(clientId)) {
                return key;
            }
        }
        return null;
    }
    
    private boolean haveConsensus(List<Reply> replies) {
        if (replies.isEmpty()) return false;
        
        String firstResult = replies.get(0).result;
        int matchingCount = 0;
        
        for (Reply reply : replies) {
            if (reply.result.equals(firstResult)) {
                matchingCount++;
            }
        }
        
        return matchingCount >= 2 * Config.F + 1;
    }
    
    public CompletableFuture<String> getResponseFuture(String requestKey) {
        return pendingRequests.get(requestKey);
    }
}