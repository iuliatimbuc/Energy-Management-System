package ro.ds.load_balancer.ring;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 *  decide ce replica primeste fiecare device
 */
@Component
public class ConsistentHashRing {

    private final int virtualNodes;
    private volatile TreeMap<Long, Integer> ring = new TreeMap<>();
    private volatile List<Integer> replicas = List.of();

    public ConsistentHashRing(@Value("${lb.virtual-nodes}") int virtualNodes,
                              @Value("${lb.replicas}") int initialReplicas) {
        this.virtualNodes = virtualNodes;
        rebuild(java.util.stream.IntStream.rangeClosed(1, initialReplicas).boxed().toList());
    }

    /** reconstruieste inelul doar daca s-a schimbat lista de replici; intoarce true daca s-a schimbat */
    public synchronized boolean rebuild(List<Integer> newReplicas) {
        List<Integer> sorted = newReplicas.stream().sorted().toList();
        if (sorted.equals(replicas)) return false;
        TreeMap<Long, Integer> r = new TreeMap<>();
        for (int replica : sorted) {
            for (int v = 0; v < virtualNodes; v++) {
                r.put(hash("replica-" + replica + "#" + v), replica);
            }
        }
        ring = r;
        replicas = sorted;
        return true;
    }

    // ne zice la ce replica merge un device
    public int replicaFor(String key) {
        TreeMap<Long, Integer> r = ring;
        if (r.isEmpty()) throw new IllegalStateException("No monitoring replica available");
        Map.Entry<Long, Integer> e = r.ceilingEntry(hash(key));
        return (e != null ? e : r.firstEntry()).getValue();   // inel: dupa ultimul punct revenim la primul
    }

    public List<Integer> replicas() {
        return replicas;
    }

    // transforma un text intr-un numar = pozitia pe inel
    // MD5 -> primii 8 bytes -> long; acelasi text da mereu acelasi numar
    static long hash(String key) {
        try {
            byte[] d = MessageDigest.getInstance("MD5").digest(key.getBytes(StandardCharsets.UTF_8));
            long h = 0;
            for (int i = 0; i < 8; i++)
                h = (h << 8) | (d[i] & 0xFF);
            return h;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}