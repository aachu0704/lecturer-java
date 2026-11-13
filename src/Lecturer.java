/**
 * Lecturer entity model representing a faculty member record.
 */
public class Lecturer {
    private int id;
    private String name;
    private String email;
    private String password;
    private String department;
    private String subject;
    private String roomNumber;
    private String status;
    private String message;
    private String updatedAt;

    public Lecturer() {}

    public Lecturer(int id, String name, String email, String department, String subject,
                    String roomNumber, String status, String message, String updatedAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.department = department;
        this.subject = subject;
        this.roomNumber = roomNumber;
        this.status = status;
        this.message = message;
        this.updatedAt = updatedAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getRoomNumber() { return roomNumber; }
    public void setRoomNumber(String roomNumber) { this.roomNumber = roomNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
