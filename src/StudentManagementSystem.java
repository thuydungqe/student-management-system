import java.util.*;

class Student {
    private String id;
    private String name;
    private List<Enrollment> enrollments;

    public Student(String id, String name) {
        this.id = id;
        this.name = name;
        this.enrollments = new ArrayList<>();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public List<Enrollment> getEnrollments() { return enrollments; }

    public void addEnrollment(Enrollment e) {
        enrollments.add(e);
    }

    public double calculateGPA() {
        if (enrollments.isEmpty()) return 0.0;
        double totalPoints = 0;
        int totalCredits = 0;
        for (Enrollment e : enrollments) {
            totalPoints += e.getGrade() * e.getCourse().getCredits();
            totalCredits += e.getCourse().getCredits();
        }
        return totalCredits == 0 ? 0 : totalPoints / totalCredits;
    }

    public void printTranscript() {
        System.out.println("Transcript for " + name + " (" + id + "):");
        for (Enrollment e : enrollments) {
            System.out.println("- " + e.getCourse().getCode() + " " + e.getCourse().getName() +
                               " | Grade: " + e.getGrade() +
                               " | Attendance: " + e.getAttendance() + "%");
        }
        System.out.println("GPA: " + String.format("%.2f", calculateGPA()));
    }
}

class Course {
    private String code;
    private String name;
    private int credits;
    private String instructor;

    public Course(String code, String name, int credits, String instructor) {
        this.code = code;
        this.name = name;
        this.credits = credits;
        this.instructor = instructor;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public int getCredits() { return credits; }
    public String getInstructor() { return instructor; }
}

class Enrollment {
    private Student student;
    private Course course;
    private double grade;        
    private int attendance;      

    public Enrollment(Student s, Course c) {
        this.student = s;
        this.course = c;
        this.grade = 0;
        this.attendance = 0;
    }

    public Course getCourse() { return course; }
    public double getGrade() { return grade; }
    public int getAttendance() { return attendance; }

    public void setGrade(double grade) { this.grade = grade; }
    public void setAttendance(int attendance) { this.attendance = attendance; }
}

class StudentManager {
    private List<Student> students = new ArrayList<>();
    private List<Course> courses = new ArrayList<>();

    public void addStudent(String id, String name) {
        students.add(new Student(id, name));
    }

    public void addCourse(String code, String name, int credits, String instructor) {
        courses.add(new Course(code, name, credits, instructor));
    }

    public Student findStudent(String id) {
        for (Student s : students) {
            if (s.getId().equals(id)) return s;
        }
        return null;
    }

    public Course findCourse(String code) {
        for (Course c : courses) {
            if (c.getCode().equals(code)) return c;
        }
        return null;
    }

    public void enrollStudent(String studentId, String courseCode) {
        Student s = findStudent(studentId);
        Course c = findCourse(courseCode);
        if (s != null && c != null) {
            Enrollment e = new Enrollment(s, c);
            s.addEnrollment(e);
            System.out.println("Student " + s.getName() + " enrolled in " + c.getName());
        } else {
            System.out.println("Enrollment failed: student or course not found.");
        }
    }

    public void printAllStudents() {
        for (Student s : students) {
            System.out.println(s.getId() + " - " + s.getName());
        }
    }

    public void printAllCourses() {
        for (Course c : courses) {
            System.out.println(c.getCode() + " - " + c.getName() + " (" + c.getCredits() + " credits)");
        }
    }
}

public class StudentManagementSystem {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        StudentManager sms = new StudentManager();

        sms.addStudent("S001", "Minh");
        sms.addStudent("S002", "Linh");
        sms.addCourse("CS101", "Intro to CS", 3, "Dr. An");
        sms.addCourse("MA101", "Calculus I", 4, "Dr. Bao");

        while (true) {
            System.out.println("\n===== MENU =====");
            System.out.println("1. Show students");
            System.out.println("2. Show courses");
            System.out.println("3. Enroll student in a course");
            System.out.println("4. View transcript");
            System.out.println("0. Exit");
            System.out.print("Choose: ");
            int choice = sc.nextInt(); sc.nextLine();

            switch (choice) {
                case 1: sms.printAllStudents(); break;
                case 2: sms.printAllCourses(); break;
                case 3:
                    System.out.print("Enter student ID: ");
                    String sid = sc.nextLine();
                    System.out.print("Enter course code: ");
                    String cid = sc.nextLine();
                    sms.enrollStudent(sid, cid);
                    break;
                case 4:
                    System.out.print("Enter student ID: ");
                    String sid2 = sc.nextLine();
                    Student s = sms.findStudent(sid2);
                    if (s != null) s.printTranscript();
                    else System.out.println("Student not found.");
                    break;
                case 0: System.exit(0);
                default: System.out.println("Invalid choice.");
            }
        }
    }
}
