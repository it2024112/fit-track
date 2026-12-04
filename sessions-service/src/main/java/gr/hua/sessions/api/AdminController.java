package gr.hua.sessions.api;

import gr.hua.sessions.fault.FaultConfig;
import gr.hua.sessions.fault.FaultSettings;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

// Ρύθμιση βλαβών, μόνο για tests και demo. Θέλει το ADMIN token (TokenFilter).
// Το FitTrack δεν το καλεί ποτέ.
@RestController
@RequestMapping("/admin/faults")
public class AdminController {

    private final FaultSettings settings;

    public AdminController(FaultSettings settings) {
        this.settings = settings;
    }

    @PostMapping
    public FaultConfig set(@Valid @RequestBody FaultConfig config) {
        settings.set(config);
        return settings.get();
    }

    @DeleteMapping
    public FaultConfig reset() {
        settings.reset();
        return settings.get();
    }
}