import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class Replica extends Thread {
    private final int replicaId;
    private final ServerSocket serverSocket;
    private final int viewNumber = 0;
    private long sequenceNumber = 0;
    private final Map<String, Request> pendingRequests = new ConcurrentHashMap<>();
    private final Map<String, List<Message>> prepares = new ConcurrentHashMap<>();
    private final Map<String, List<Message>> commits = new ConcurrentHashMap<>();
    private final Map<Long, String> executedSequences = new ConcurrentHashMap<>();
    
    public Replica(int replicaId) throws IOException {
        this.replicaId = replicaId;
        this.serverSocket = new ServerSocket(Config.getReplicaPort(replicaId));
        System.out.println("🔧 Replica " + replicaId + " listening on port " + Config.getReplicaPort(replicaId));
    }
    
    @Override
    public void run() {
        while (true) {
            try {
                Socket clientSocket = serverSocket.accept();
                new ReplicaHandler(clientSocket).start();
            } catch (IOException e) {
                System.err.println("❌ Replica " + replicaId + " accept error: " + e.getMessage());
                break;
            }
        }
    }

    public Map<String, Request> getPendingRequests() {
        return pendingRequests;
    }
    
    private class ReplicaHandler extends Thread {
        private final Socket socket;
        
        public ReplicaHandler(Socket socket) {
            this.socket = socket;
        }
        
        @Override
        public void run() {
            try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
                 ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
                
                Object obj = in.readObject();
                
                if (obj instanceof Request) {
                    handleRequest((Request) obj, out);
                } else if (obj instanceof Message) {
                    handleMessage((Message) obj, out);
                }
                
            } catch (Exception e) {
                System.err.println("❌ ReplicaHandler error: " + e.getMessage());
            }
        }
    }
    
    private void handleRequest(Request request, ObjectOutputStream out) {
        System.out.println("🔔 Replica " + replicaId + " received request: " + request);
        
        try {
            // Store the request
            pendingRequests.put(request.digest, request);
            
            // If primary, create pre-prepare message
            if (isPrimary()) {
                sequenceNumber++;
                Message prePrepare = new Message(Message.Type.PRE_PREPARE, viewNumber, 
                                               sequenceNumber, request.digest, request, replicaId);
                prePrepare.sign(Config.getReplicaPrivateKey(replicaId));
                
                // Broadcast pre-prepare to all replicas
                broadcastToReplicas(prePrepare);
                System.out.println("👑 Primary replica " + replicaId + " broadcast PRE-PREPARE for seq " + sequenceNumber);
            }
            
        } catch (Exception e) {
            System.err.println("❌ Request handling error: " + e.getMessage());
        }
    }
    
    private void handleMessage(Message message, ObjectOutputStream out) {
        try {
            // Verify message signature
            if (!message.verify(Config.getReplicaPublicKey(message.replicaId))) {
                System.err.println("❌ Invalid signature in message from replica " + message.replicaId);
                return;
            }
            
            switch (message.type) {
                case PRE_PREPARE:
                    handlePrePrepare(message);
                    break;
                case PREPARE:
                    handlePrepare(message);
                    break;
                case COMMIT:
                    handleCommit(message);
                    break;
                default:
                    System.err.println("❌ Unknown message type: " + message.type);
            }
            
        } catch (Exception e) {
            System.err.println("❌ Message handling error: " + e.getMessage());
        }
    }
    
    private void handlePrePrepare(Message prePrepare) {
        System.out.println("📨 Replica " + replicaId + " received PRE-PREPARE from " + prePrepare.replicaId);
        
        try {
            // Verify pre-prepare conditions
            if (!isPrimary(prePrepare.replicaId) || prePrepare.viewNumber != viewNumber) {
                System.err.println("❌ Invalid PRE-PREPARE");
                return;
            }
            
            // Store the request if not already stored
            if (!pendingRequests.containsKey(prePrepare.digest)) {
                pendingRequests.put(prePrepare.digest, prePrepare.request);
            }
            
            // Create and broadcast prepare message
            Message prepare = new Message(Message.Type.PREPARE, viewNumber, 
                                        prePrepare.sequenceNumber, prePrepare.digest, 
                                        null, replicaId);
            prepare.sign(Config.getReplicaPrivateKey(replicaId));
            
            broadcastToReplicas(prepare);
            System.out.println("📤 Replica " + replicaId + " broadcast PREPARE for seq " + prePrepare.sequenceNumber);
            
        } catch (Exception e) {
            System.err.println("❌ PRE-PREPARE handling error: " + e.getMessage());
        }
    }
    
    private void handlePrepare(Message prepare) {
        String key = prepare.viewNumber + "-" + prepare.sequenceNumber + "-" + prepare.digest;
        
        prepares.computeIfAbsent(key, k -> new ArrayList<>()).add(prepare);
        System.out.println("📊 Replica " + replicaId + " collected " + prepares.get(key).size() + " PREPARE messages");
        
        // Check if we have enough prepare messages (2F)
        if (prepares.get(key).size() >= 2 * Config.F) {
            try {
                // Broadcast commit message
                Message commit = new Message(Message.Type.COMMIT, prepare.viewNumber, 
                                           prepare.sequenceNumber, prepare.digest, null, replicaId);
                commit.sign(Config.getReplicaPrivateKey(replicaId));
                
                broadcastToReplicas(commit);
                System.out.println("✅ Replica " + replicaId + " broadcast COMMIT for seq " + prepare.sequenceNumber);
                
            } catch (Exception e) {
                System.err.println("❌ COMMIT creation error: " + e.getMessage());
            }
        }
    }
    
    private void handleCommit(Message commit) {
        String key = commit.viewNumber + "-" + commit.sequenceNumber + "-" + commit.digest;
        
        commits.computeIfAbsent(key, k -> new ArrayList<>()).add(commit);
        System.out.println("📊 Replica " + replicaId + " collected " + commits.get(key).size() + " COMMIT messages");
        
        // Check if we have enough commit messages (2F + 1)
        if (commits.get(key).size() >= 2 * Config.F + 1) {
            executeRequest(commit.sequenceNumber, commit.digest);
        }
    }
    
    private void executeRequest(long seqNumber, String digest) {
        // Check if already executed
        if (executedSequences.containsKey(seqNumber)) {
            return;
        }
        
        Request request = pendingRequests.get(digest);
        if (request == null) {
            System.err.println("❌ Request not found for digest: " + digest);
            return;
        }
        
        try {
            // Execute the operation
            String result = executeOperation(request);
            
            // Send reply to client manager
            sendReplyToClientManager(request, result, seqNumber);
            
            // Mark as executed
            executedSequences.put(seqNumber, digest);
            System.out.println("🎯 Replica " + replicaId + " executed request seq " + seqNumber + ": " + result);
            
            // Cleanup
            pendingRequests.remove(digest);
            
        } catch (Exception e) {
            System.err.println("❌ Request execution error: " + e.getMessage());
        }
    }
    
    private String executeOperation(Request request) {
        switch (request.operation) {
            case TRANSFER:
                return executeTransfer(request);
            case BALANCE_QUERY:
                return executeBalanceQuery(request);
            default:
                return "ERROR: Unknown operation";
        }
    }
    
    private String executeTransfer(Request request) {
        // Validate and execute the transfer
        if (Database.validateTransfer(request.fromAccount, request.toAccount, request.amount)) {
            Database.executeTransfer(request.fromAccount, request.toAccount, request.amount);
            
            String result = String.format("TRANSFER: %s -> %s, Amount: %.2f, Status: SUCCESS", 
                                        request.fromAccount, request.toAccount, (double)request.amount);
            
            // Add balance information to the result
            double fromBalance = Database.getAccountBalance(request.fromAccount);
            double toBalance = Database.getAccountBalance(request.toAccount);
            result += String.format(" | Balances: %s=%.2f, %s=%.2f", 
                                  request.fromAccount, fromBalance, request.toAccount, toBalance);
            
            return result;
        } else {
            return String.format("TRANSFER: %s -> %s, Amount: %.2f, Status: FAILED - Insufficient funds or invalid account", 
                               request.fromAccount, request.toAccount, (double)request.amount);
        }
    }
    
    private String executeBalanceQuery(Request request) {
        // Get real balance from database
        double balance = Database.getAccountBalance(request.fromAccount);
        return String.format("BALANCE: %s, Amount: %.2f", request.fromAccount, balance);
    }
    
    private void sendReplyToClientManager(Request request, String result, long seqNumber) {
        try (Socket socket = new Socket("localhost", Config.CLIENT_MANAGER_PORT);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            
            Reply reply = new Reply(request.clientId, result, replicaId, viewNumber, seqNumber);
            reply.sign(Config.getReplicaPrivateKey(replicaId));
            
            out.writeObject(reply);
            System.out.println("📤 Replica " + replicaId + " sent reply to ClientManager");
            
        } catch (IOException e) {
            System.err.println("❌ Failed to send reply to ClientManager: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("❌ Reply creation error: " + e.getMessage());
        }
    }
    
    private void broadcastToReplicas(Message message) {
        for (int i = 0; i < Config.N; i++) {
            if (i != replicaId && Config.live.contains(i)) {
                sendToReplica(message, i);
            }
        }
    }
    
    private void sendToReplica(Message message, int targetReplicaId) {
        try (Socket socket = new Socket("localhost", Config.getReplicaPort(targetReplicaId));
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            
            out.writeObject(message);
            
        } catch (IOException e) {
            System.err.println("❌ Failed to send to replica " + targetReplicaId + ": " + e.getMessage());
            Config.live.remove(targetReplicaId);
        }
    }
    
    private boolean isPrimary() {
        return isPrimary(replicaId);
    }
    
    private boolean isPrimary(int replicaId) {
        return replicaId == (viewNumber % Config.N);
    }
}