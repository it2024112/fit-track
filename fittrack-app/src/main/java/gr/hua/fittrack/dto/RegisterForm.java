package gr.hua.fittrack.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Τα στοιχεία που στέλνει η φόρμα εγγραφής. */
public class RegisterForm {

    @NotBlank(message = "Το ονοματεπώνυμο είναι υποχρεωτικό")
    @Size(max = 100, message = "Το ονοματεπώνυμο έχει έως 100 χαρακτήρες")
    private String fullName;

    @NotBlank(message = "Το email είναι υποχρεωτικό")
    @Email(message = "Το email δεν είναι έγκυρο")
    @Size(max = 255, message = "Το email είναι πολύ μεγάλο")
    private String email;

    @NotBlank(message = "Ο κωδικός είναι υποχρεωτικός")
    @Size(min = 8, max = 72, message = "Ο κωδικός πρέπει να έχει 8 έως 72 χαρακτήρες")
    private String password;

    @NotBlank(message = "Επιβεβαιώστε τον κωδικό")
    private String confirmPassword;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
}