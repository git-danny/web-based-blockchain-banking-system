import java.io.*;
import java.security.*;
import java.util.*;

public class Message implements Serializable {
    private static final long serialVersionUID = 1L;
    
    public enum Type {
        PRE_PREPARE, PREPARE, COMMIT, REPLY, REQUEST
    }
    
    public Type type;
    public int viewNumber;
    public long sequenceNumber;
    public String digest;
    public Request request;
    public int replicaId;
    public byte[] signature;
    
    public Message(Type type, int viewNumber, long sequenceNumber, String digest, 
                  Request request, int replicaId) {
        this.type = type;
        this.viewNumber = viewNumber;
        this.sequenceNumber = sequenceNumber;
        this.digest = digest;
        this.request = request;
        this.replicaId = replicaId;
    }
    
    public void sign(PrivateKey privateKey) throws Exception {
        String data = type + "|" + viewNumber + "|" + sequenceNumber + "|" + digest + "|" + replicaId;
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privateKey);
        sig.update(data.getBytes());
        this.signature = sig.sign();
    }
    
    public boolean verify(PublicKey publicKey) throws Exception {
        if (signature == null) return false;
        
        String data = type + "|" + viewNumber + "|" + sequenceNumber + "|" + digest + "|" + replicaId;
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initVerify(publicKey);
        sig.update(data.getBytes());
        return sig.verify(signature);
    }
    
    public static Message deserialize(byte[] data) throws IOException, ClassNotFoundException {
        try (ByteArrayInputStream bis = new ByteArrayInputStream(data);
             ObjectInputStream ois = new ObjectInputStream(bis)) {
            return (Message) ois.readObject();
        }
    }
    
    public byte[] serialize() throws IOException {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(this);
            return bos.toByteArray();
        }
    }
    
    @Override
    public String toString() {
        return String.format("Message{type=%s, view=%d, seq=%d, digest=%s, replica=%d}", 
                           type, viewNumber, sequenceNumber, 
                           digest.substring(0, Math.min(8, digest.length())), 
                           replicaId);
    }
}