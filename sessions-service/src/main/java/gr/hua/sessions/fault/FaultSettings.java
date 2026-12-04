package gr.hua.sessions.fault;

import org.springframework.stereotype.Component;

// Η τωρινή ρύθμιση βλάβης, στη μνήμη. Αλλάζει χωρίς restart· μετά από restart ξαναγίνεται NONE.
@Component
public class FaultSettings {

    // volatile: όταν την αλλάζει ένα αίτημα, τη βλέπουν αμέσως και τα υπόλοιπα (άλλα threads)
    private volatile FaultConfig current = FaultConfig.NONE;

    public FaultConfig get() { return current; }

    public void set(FaultConfig config) { this.current = config; }

    public void reset() { this.current = FaultConfig.NONE; }
}