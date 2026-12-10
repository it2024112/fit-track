package gr.hua.fittrack.api;

import gr.hua.fittrack.service.SlotService;
import org.springframework.web.bind.annotation.*;
import gr.hua.fittrack.dto.SlotView;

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
}