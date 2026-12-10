package gr.hua.fittrack.api;

import gr.hua.fittrack.dto.CreateSlotRequest;
import gr.hua.fittrack.dto.SlotView;
import gr.hua.fittrack.service.SlotService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/slots")
public class SlotApiController {

    private final SlotService slotService;

    public SlotApiController(SlotService slotService) {
        this.slotService = slotService;
    }

    // Ελεύθερες ώρες ενός trainer (θέλει JWT, FR5)
    @GetMapping
    public List<SlotView> available(@RequestParam long trainerId) {
        return slotService.availableSlots(trainerId);
    }

    // Όλες οι ώρες του συνδεδεμένου trainer
    @GetMapping("/mine")
    public List<SlotView> mine(Authentication auth) {
        return slotService.slotsOfTrainer(auth.getName());
    }

    // Νέα ώρα του trainer (R2, R3 ελέγχονται στο SlotService)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@Valid @RequestBody CreateSlotRequest request, Authentication auth) {
        slotService.createSlot(auth.getName(), request.startTime());
    }

    // Διαγραφή ώρας (μόνο αν δεν έχει ενεργό ραντεβού)
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, Authentication auth) {
        slotService.deleteSlot(auth.getName(), id);
    }
}