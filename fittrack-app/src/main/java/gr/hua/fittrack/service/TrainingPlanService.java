package gr.hua.fittrack.service;

import gr.hua.fittrack.adapter.PlanStorage;
import gr.hua.fittrack.domain.Role;
import gr.hua.fittrack.domain.TrainingPlan;
import gr.hua.fittrack.domain.User;
import gr.hua.fittrack.dto.PlanFile;
import gr.hua.fittrack.dto.TrainingPlanView;
import gr.hua.fittrack.exception.InvalidFileException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.repository.AppointmentRepository;
import gr.hua.fittrack.repository.TrainingPlanRepository;
import gr.hua.fittrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

// Πλάνα προπόνησης: ο trainer ανεβάζει PDF για χρήστη του (FR16), ο χρήστης το βλέπει και το κατεβάζει (FR9).
// Τα αρχεία μπαίνουν στο MinIO (Α4)· στη βάση κρατάμε μόνο το όνομα και το κλειδί τους.
@Service
public class TrainingPlanService {

    public static final long MAX_FILE_SIZE = 5L * 1024 * 1024;   // 5 MB
    private static final byte[] PDF_START = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final TrainingPlanRepository trainingPlanRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PlanStorage planStorage;

    public TrainingPlanService(TrainingPlanRepository trainingPlanRepository,
                               UserRepository userRepository,
                               AppointmentRepository appointmentRepository,
                               PlanStorage planStorage) {
        this.trainingPlanRepository = trainingPlanRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.planStorage = planStorage;
    }

    // Ο trainer ανεβάζει πλάνο για χρήστη με τον οποίο έχει ραντεβού (FR16, R9).
    // Πετάει NotFoundException (ο χρήστης δεν είναι "δικός" του) ή InvalidFileException (λάθος αρχείο).
    public TrainingPlanView upload(String trainerEmail, long userId, String fileName, byte[] content) {
        User trainer = findUser(trainerEmail, Role.TRAINER);
        if (!appointmentRepository.existsBySlotTrainerIdAndUserId(trainer.getId(), userId)) {
            throw new NotFoundException("Ο χρήστης δεν βρέθηκε.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε."));

        checkPdf(fileName, content);

        // Πρώτα το αρχείο στο MinIO και μετά η εγγραφή στη βάση.
        // Αν αποτύχει η βάση, σβήνουμε το αρχείο, ώστε να μη μείνει "ορφανό".
        String objectKey = "plans/" + UUID.randomUUID() + ".pdf";
        planStorage.save(objectKey, content, "application/pdf");
        try {
            TrainingPlan plan = trainingPlanRepository.save(
                    new TrainingPlan(trainer, user, cleanFileName(fileName), objectKey));
            return TrainingPlanView.from(plan);
        } catch (RuntimeException e) {
            planStorage.delete(objectKey);
            throw e;
        }
    }

    // Τα πλάνα του χρήστη, νεότερο πρώτο (FR9, R9: μόνο τα δικά του).
    @Transactional(readOnly = true)
    public List<TrainingPlanView> listForUser(String userEmail) {
        User user = findUser(userEmail, Role.USER);
        return trainingPlanRepository.findByUserIdOrderByUploadedAtDesc(user.getId())
                .stream().map(TrainingPlanView::from).toList();
    }

    // Τα πλάνα που ανέβασε ο trainer, νεότερο πρώτο.
    @Transactional(readOnly = true)
    public List<TrainingPlanView> listForTrainer(String trainerEmail) {
        User trainer = findUser(trainerEmail, Role.TRAINER);
        return trainingPlanRepository.findByTrainerIdOrderByUploadedAtDesc(trainer.getId())
                .stream().map(TrainingPlanView::from).toList();
    }

    // Κατέβασμα: επιτρέπεται μόνο στον χρήστη του πλάνου και στον trainer που το ανέβασε (R9, Α4).
    // Σε όλους τους άλλους "δεν βρέθηκε", ώστε να μη μαθαίνουν ότι υπάρχει.
    public PlanFile download(String email, long planId) {
        User me = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("Ο λογαριασμός δεν βρέθηκε."));
        TrainingPlan plan = trainingPlanRepository.findById(planId)
                .filter(p -> p.getUser().getId().equals(me.getId())
                        || p.getTrainer().getId().equals(me.getId()))
                .orElseThrow(() -> new NotFoundException("Το πλάνο δεν βρέθηκε."));
        return new PlanFile(plan.getFileName(), planStorage.load(plan.getObjectKey()));
    }

    // Μόνο PDF, όχι άδειο, έως 5 MB. Ελέγχουμε και την κατάληξη και τα πρώτα bytes του αρχείου ("%PDF-"),
    // γιατί την κατάληξη μπορεί να την αλλάξει οποιοσδήποτε.
    private void checkPdf(String fileName, byte[] content) {
        if (content == null || content.length == 0) {
            throw new InvalidFileException("Το αρχείο είναι άδειο.");
        }
        if (content.length > MAX_FILE_SIZE) {
            throw new InvalidFileException("Το αρχείο είναι μεγαλύτερο από 5 MB.");
        }
        boolean pdfName = fileName != null && fileName.toLowerCase().endsWith(".pdf");
        boolean pdfContent = content.length >= PDF_START.length
                && Arrays.equals(Arrays.copyOf(content, PDF_START.length), PDF_START);
        if (!pdfName || !pdfContent) {
            throw new InvalidFileException("Δεκτά είναι μόνο αρχεία PDF.");
        }
    }

    // Κρατάμε μόνο το όνομα του αρχείου (χωρίς φάκελο) και το πολύ 255 χαρακτήρες.
    private String cleanFileName(String fileName) {
        String name = fileName.substring(Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1);
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    // Βρίσκει τον συνδεδεμένο λογαριασμό από το email και ελέγχει τον ρόλο.
    private User findUser(String email, Role role) {
        return userRepository.findByEmail(email)
                .filter(u -> u.getRole() == role)
                .orElseThrow(() -> new NotFoundException("Ο λογαριασμός δεν βρέθηκε."));
    }
}