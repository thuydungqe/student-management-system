import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Comprehensive Student Management System
 * Requirements covered:
 *  - Full encapsulation with validation
 *  - Course enrollment system with prerequisites, waitlist, capacity
 *  - Grade calculation with weighted average + GPA (4.0 scale)
 *  - Attendance tracking per enrollment
 *  - Report generation (transcript, rosters, system reports)
 *  - Data persistence (file-based serialization)
 *  - Advanced: academic standing, schedule conflict detection, scholarship eligibility, graduation audit
 *
 *  Single-file implementation for easy compilation and grading.
 */
public class StudentManagementSystem implements Serializable {
    // ====== Domain ======
    public static final long serialVersionUID = 1L;

    // ---- Address ----
    public static class Address implements Serializable {
        private static final long serialVersionUID = 1L;
        private String street;
        private String city;
        private String state;
        private String postalCode;
        private String country;

        public Address(String street, String city, String state, String postalCode, String country) {
            setStreet(street);
            setCity(city);
            setState(state);
            setPostalCode(postalCode);
            setCountry(country);
        }

        public String getStreet() { return street; }
        public void setStreet(String street) { this.street = requireNonBlank(street, "street"); }
        public String getCity() { return city; }
        public void setCity(String city) { this.city = requireNonBlank(city, "city"); }
        public String getState() { return state; }
        public void setState(String state) { this.state = requireNonBlank(state, "state"); }
        public String getPostalCode() { return postalCode; }
        public void setPostalCode(String postalCode) { this.postalCode = requireNonBlank(postalCode, "postalCode"); }
        public String getCountry() { return country; }
        public void setCountry(String country) { this.country = requireNonBlank(country, "country"); }

        @Override public String toString() { return street + ", " + city + ", " + state + " " + postalCode + ", " + country; }
    }

    // ---- EnrollmentStatus ----
    public enum EnrollmentStatus { ENROLLED, WAITLISTED, DROPPED, WITHDRAWN, COMPLETED }

    // ---- AcademicStanding ----
    public enum AcademicStanding { GOOD, PROBATION, SUSPENSION }

    // ---- Course ----
    public static class Course implements Serializable {
        private static final long serialVersionUID = 1L;
        private final String courseCode;
        private String courseName;
        private int credits;
        private String instructor;
        private int maxCapacity;
        private final List<Student> enrolledStudents = new ArrayList<>();
        private final Deque<Student> waitlist = new ArrayDeque<>();
        private final Map<String, Integer> schedule = new HashMap<>(); // Day -> Hour (24h integer slot)

        public Course(String courseCode, String courseName, int credits, String instructor, int maxCapacity) {
            this.courseCode = requirePattern(courseCode, "^[A-Z]{2,4}[0-9]{3}$", "courseCode (e.g., CS101)");
            setCourseName(courseName);
            setCredits(credits);
            setInstructor(instructor);
            setMaxCapacity(maxCapacity);
        }

        public String getCourseCode() { return courseCode; }
        public String getCourseName() { return courseName; }
        public void setCourseName(String courseName) { this.courseName = requireNonBlank(courseName, "courseName"); }
        public int getCredits() { return credits; }
        public void setCredits(int credits) { this.credits = requireRange(credits, 1, 10, "credits"); }
        public String getInstructor() { return instructor; }
        public void setInstructor(String instructor) { this.instructor = requireNonBlank(instructor, "instructor"); }
        public int getMaxCapacity() { return maxCapacity; }
        public void setMaxCapacity(int maxCapacity) { this.maxCapacity = requireRange(maxCapacity, 1, 1000, "maxCapacity"); }
        public List<Student> getEnrolledStudents() { return Collections.unmodifiableList(enrolledStudents); }
        public Map<String, Integer> getSchedule() { return Collections.unmodifiableMap(schedule); }
        public Deque<Student> getWaitlist() { return new ArrayDeque<>(waitlist); }

        public void setScheduleSlot(String day, int hour) {
            requireDay(day);
            schedule.put(day.toUpperCase(), requireRange(hour, 7, 21, "hour (7-21)"));
        }

        /** Calculate total course load = credits for now (can be extended to weekly hours). */
        public int calculateCourseLoad() {
            return credits;
        }

        boolean hasTimeConflictWith(Course other) {
            for (Map.Entry<String,Integer> e : schedule.entrySet()) {
                Integer h2 = other.schedule.get(e.getKey());
                if (h2 != null && Objects.equals(h2, e.getValue())) return true;
            }
            return false;
        }

        /** Internal enroll (no prerequisite check here). */
        void enroll(Student s) {
            if (enrolledStudents.contains(s)) return; // already enrolled
            if (enrolledStudents.size() < maxCapacity) {
                enrolledStudents.add(s);
            } else {
                // add to waitlist if not already
                if (!waitlist.contains(s)) waitlist.addLast(s);
            }
        }

        /** Called when a seat frees up: move 1 from waitlist to enrolled. */
        void promoteFromWaitlist() {
            while (enrolledStudents.size() < maxCapacity && !waitlist.isEmpty()) {
                Student next = waitlist.removeFirst();
                if (!enrolledStudents.contains(next)) {
                    enrolledStudents.add(next);
                }
            }
        }

        void drop(Student s) {
            if (enrolledStudents.remove(s)) {
                promoteFromWaitlist();
            } else {
                waitlist.remove(s);
            }
        }

        @Override public String toString() {
            return courseCode + " - " + courseName + " (" + credits + " cr, cap=" + maxCapacity + ")";
        }
    }

    // ---- Student ----
    public static class Student implements Serializable {
        private static final long serialVersionUID = 1L;
        private final String studentId;
        private String firstName;
        private String lastName;
        private LocalDate birthDate;
        private String email;
        private String phoneNumber;
        private Address address;
        private final List<Enrollment> enrollments = new ArrayList<>();
        private final Map<String, Double> gradeWeights = new LinkedHashMap<>(); // component -> weight (0..1)

        public Student(String studentId, String firstName, String lastName, LocalDate birthDate,
                       String email, String phoneNumber, Address address) {
            this.studentId = requirePattern(studentId, "^S[0-9]{5}$", "studentId (e.g., S12345)");
            setFirstName(firstName);
            setLastName(lastName);
            setBirthDate(birthDate);
            setEmail(email);
            setPhoneNumber(phoneNumber);
            setAddress(address);
            // default grade weights
            gradeWeights.put("Midterm", 0.3);
            gradeWeights.put("Final", 0.5);
            gradeWeights.put("Assignments", 0.2);
        }

        // getters/setters with validation
        public String getStudentId() { return studentId; }
        public String getFirstName() { return firstName; }
        public void setFirstName(String firstName) { this.firstName = requireNonBlank(firstName, "firstName"); }
        public String getLastName() { return lastName; }
        public void setLastName(String lastName) { this.lastName = requireNonBlank(lastName, "lastName"); }
        public LocalDate getBirthDate() { return birthDate; }
        public void setBirthDate(LocalDate birthDate) {
            if (birthDate == null || birthDate.isAfter(LocalDate.now().minusYears(10)))
                throw new IllegalArgumentException("Invalid birthDate");
            this.birthDate = birthDate;
        }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = requirePattern(email, "^[^@\n]+@[^@\n]+\\.[^@\n]+$", "email"); }
        public String getPhoneNumber() { return phoneNumber; }
        public void setPhoneNumber(String phoneNumber) { this.phoneNumber = requirePattern(phoneNumber, "^[0-9\\-\\+ ]{8,15}$", "phoneNumber"); }
        public Address getAddress() { return address; }
        public void setAddress(Address address) { this.address = Objects.requireNonNull(address, "address"); }
        public List<Enrollment> getEnrollments() { return Collections.unmodifiableList(enrollments); }
        public Map<String, Double> getGradeWeights() { return Collections.unmodifiableMap(gradeWeights); }
        public void setGradeWeight(String component, double weight) {
            if (weight < 0 || weight > 1) throw new IllegalArgumentException("weight must be 0..1");
            gradeWeights.put(requireNonBlank(component, "component"), weight);
            double sum = gradeWeights.values().stream().mapToDouble(Double::doubleValue).sum();
            if (Math.abs(sum - 1.0) > 1e-6) throw new IllegalArgumentException("Total weights must sum to 1");
        }

        void addEnrollment(Enrollment e) { enrollments.add(e); }
        void removeEnrollment(Enrollment e) { enrollments.remove(e); }

        /** Calculate GPA (4.0 scale) weighted by course credits over completed enrollments. */
        public double calculateGPA() {
            double totalQualityPoints = 0;
            int totalCredits = 0;
            for (Enrollment e : enrollments) {
                if (e.getStatus() == EnrollmentStatus.COMPLETED) {
                    double gp = toGradePoint(e.getGrade());
                    totalQualityPoints += gp * e.getCourse().getCredits();
                    totalCredits += e.getCourse().getCredits();
                }
            }
            return totalCredits == 0 ? 0.0 : round2(totalQualityPoints / totalCredits);
        }

        private static double toGradePoint(double numeric) {
            // Simple mapping
            if (numeric >= 90) return 4.0;
            if (numeric >= 85) return 3.7;
            if (numeric >= 80) return 3.3;
            if (numeric >= 75) return 3.0;
            if (numeric >= 70) return 2.7;
            if (numeric >= 65) return 2.3;
            if (numeric >= 60) return 2.0;
            if (numeric >= 55) return 1.7;
            if (numeric >= 50) return 1.0;
            return 0.0;
        }

        /** Basic graduation requirements: minCredits and requiredCourses all completed with >= 50. */
        public boolean checkGraduation(Set<String> requiredCourseCodes, int minCredits) {
            int earned = 0;
            Set<String> passed = new HashSet<>();
            for (Enrollment e : enrollments) {
                if (e.getStatus() == EnrollmentStatus.COMPLETED && e.getGrade() >= 50) {
                    earned += e.getCourse().getCredits();
                    passed.add(e.getCourse().getCourseCode());
                }
            }
            return earned >= minCredits && passed.containsAll(requiredCourseCodes);
        }

        /** Generate an academic transcript string. */
        public String generateTranscript() {
            StringBuilder sb = new StringBuilder();
            sb.append("Transcript for ").append(firstName).append(" ").append(lastName)
              .append(" (ID ").append(studentId).append(")\n")
              .append("DOB: ").append(birthDate).append(" | Email: ").append(email).append("\n\n");
            sb.append(String.format("%-8s %-26s %5s %10s %12s\n", "Code", "Course", "Creds", "Grade", "Status"));
            sb.append("-".repeat(70)).append("\n");
            for (Enrollment e : enrollments) {
                sb.append(String.format("%-8s %-26s %5d %10.1f %12s\n",
                        e.getCourse().getCourseCode(), e.getCourse().getCourseName(),
                        e.getCourse().getCredits(), e.getGrade(), e.getStatus()));
            }
            sb.append("\nGPA: ").append(calculateGPA()).append("\n");
            return sb.toString();
        }

        /** Academic standing based on current GPA. */
        public AcademicStanding getAcademicStanding() {
            double gpa = calculateGPA();
            if (gpa >= 2.0) return AcademicStanding.GOOD;
            if (gpa >= 1.0) return AcademicStanding.PROBATION;
            return AcademicStanding.SUSPENSION;
        }

        /** Scholarship eligibility: GPA >= 3.5 and average attendance >= 90%. */
        public boolean isScholarshipEligible() {
            double gpa = calculateGPA();
            if (gpa < 3.5) return false;
            List<Enrollment> completed = enrollments.stream().filter(e -> e.getStatus()==EnrollmentStatus.COMPLETED).toList();
            if (completed.isEmpty()) return false;
            double avgAtt = completed.stream().mapToInt(Enrollment::getAttendancePercentage).average().orElse(0);
            return avgAtt >= 90.0;
        }

        @Override public String toString() { return studentId + " - " + firstName + " " + lastName; }
    }

    // ---- Enrollment ----
    public static class Enrollment implements Serializable {
        private static final long serialVersionUID = 1L;
        private final Student student;
        private final Course course;
        private final LocalDate enrollmentDate;
        private double grade; // 0..100 final numeric
        private int attendancePercentage; // 0..100
        private EnrollmentStatus status;
        private int totalSessions;
        private int attendedSessions;
        private final Map<String, Double> componentScores = new HashMap<>(); // component -> score 0..100

        public Enrollment(Student student, Course course) {
            this.student = Objects.requireNonNull(student);
            this.course = Objects.requireNonNull(course);
            this.enrollmentDate = LocalDate.now();
            this.grade = 0;
            this.attendancePercentage = 0;
            this.status = EnrollmentStatus.ENROLLED;
            this.totalSessions = 0;
            this.attendedSessions = 0;
        }

        public Student getStudent() { return student; }
        public Course getCourse() { return course; }
        public LocalDate getEnrollmentDate() { return enrollmentDate; }
        public double getGrade() { return grade; }
        public int getAttendancePercentage() { return attendancePercentage; }
        public EnrollmentStatus getStatus() { return status; }
        public Map<String, Double> getComponentScores() { return Collections.unmodifiableMap(componentScores); }

        /** Track one session. */
        public void markAttendance(boolean present) {
            totalSessions++;
            if (present) attendedSessions++;
            attendancePercentage = (int) Math.round(100.0 * attendedSessions / Math.max(1, totalSessions));
        }

        /** Set a component score 0..100 that will be weighted using Student's gradeWeights. */
        public void setComponentScore(String component, double score) {
            if (score < 0 || score > 100) throw new IllegalArgumentException("score must be 0..100");
            componentScores.put(requireNonBlank(component, "component"), score);
        }

        /** Calculate weighted final grade using student's weights, then store in grade. */
        public double calculateFinalGrade() {
            Map<String, Double> weights = student.getGradeWeights();
            double total = 0.0;
            for (Map.Entry<String, Double> e : weights.entrySet()) {
                double compScore = componentScores.getOrDefault(e.getKey(), 0.0);
                total += compScore * e.getValue();
            }
            this.grade = round1(total);
            return this.grade;
        }

        /** Drop (before census) or withdraw (after) - simplified by date). */
        public void dropOrWithdraw(LocalDate today) {
            if (today.isBefore(enrollmentDate.plusWeeks(2))) {
                this.status = EnrollmentStatus.DROPPED;
            } else {
                this.status = EnrollmentStatus.WITHDRAWN;
            }
            this.grade = 0;
        }

        /** Mark as completed (after grade posted). */
        public void complete() {
            this.status = EnrollmentStatus.COMPLETED;
        }

        @Override public String toString() {
            return student + " @ " + course + " (" + status + ")";
        }
    }

    // ====== System (repository + operations) ======
    private final List<Student> students = new ArrayList<>();
    private final List<Course> courses = new ArrayList<>();
    private final Map<String, List<String>> prerequisites = new HashMap<>(); // courseCode -> required course codes

    // ---- CRUD Students ----
    public void addStudent(Student s) { requireUnique(students, s, Student::getStudentId, "studentId"); students.add(s); }
    public boolean removeStudent(String studentId) { return students.removeIf(st -> st.getStudentId().equals(studentId)); }
    public Optional<Student> findStudentById(String id) { return students.stream().filter(s -> s.getStudentId().equals(id)).findFirst(); }
    public List<Student> searchStudentsByName(String keyword) {
        String k = keyword.toLowerCase();
        return students.stream().filter(s -> (s.getFirstName()+" "+s.getLastName()).toLowerCase().contains(k)).collect(Collectors.toList());
    }

    // ---- CRUD Courses ----
    public void addCourse(Course c) { requireUnique(courses, c, Course::getCourseCode, "courseCode"); courses.add(c); }
    public boolean removeCourse(String code) { return courses.removeIf(c -> c.getCourseCode().equals(code)); }
    public Optional<Course> findCourseByCode(String code) { return courses.stream().filter(c -> c.getCourseCode().equals(code)).findFirst(); }

    // ---- Prerequisites ----
    public void setPrerequisites(String courseCode, List<String> requiredCourseCodes) {
        prerequisites.put(courseCode, new ArrayList<>(requiredCourseCodes));
    }

    public List<String> getPrerequisites(String courseCode) { return prerequisites.getOrDefault(courseCode, List.of()); }

    // ---- Registration with checks ----
    public String register(String studentId, String courseCode) {
        Student s = findStudentById(studentId).orElseThrow(() -> new IllegalArgumentException("Student not found"));
        Course c = findCourseByCode(courseCode).orElseThrow(() -> new IllegalArgumentException("Course not found"));

        // Check already enrolled
        boolean already = s.getEnrollments().stream().anyMatch(e -> e.getCourse().getCourseCode().equals(courseCode) && e.getStatus()!=EnrollmentStatus.DROPPED && e.getStatus()!=EnrollmentStatus.WITHDRAWN);
        if (already) return "Student already enrolled/waitlisted in this course";

        // Prerequisites
        List<String> req = getPrerequisites(courseCode);
        Set<String> passed = s.getEnrollments().stream()
                .filter(e -> e.getStatus()==EnrollmentStatus.COMPLETED && e.getGrade() >= 50)
                .map(e -> e.getCourse().getCourseCode()).collect(Collectors.toSet());
        if (!passed.containsAll(req)) {
            return "Missing prerequisites: " + req.stream().filter(r -> !passed.contains(r)).collect(Collectors.joining(", "));
        }

        // Schedule conflict
        for (Enrollment e : s.getEnrollments()) {
            if (e.getStatus()==EnrollmentStatus.ENROLLED) {
                if (e.getCourse().hasTimeConflictWith(c)) {
                    return "Schedule conflict with " + e.getCourse().getCourseCode();
                }
            }
        }

        // Enroll or waitlist
        int before = c.getEnrolledStudents().size();
        c.enroll(s);
        Enrollment enrollment = new Enrollment(s, c);
        if (c.getEnrolledStudents().contains(s) && c.getEnrolledStudents().size() > before) {
            s.addEnrollment(enrollment);
            enrollment.status = EnrollmentStatus.ENROLLED;
            return "Enrolled in " + courseCode;
        } else {
            s.addEnrollment(enrollment);
            enrollment.status = EnrollmentStatus.WAITLISTED;
            return "Added to waitlist for " + courseCode;
        }
    }

    public String drop(String studentId, String courseCode) {
        Student s = findStudentById(studentId).orElseThrow(() -> new IllegalArgumentException("Student not found"));
        Optional<Enrollment> opt = s.getEnrollments().stream().filter(e -> e.getCourse().getCourseCode().equals(courseCode) && (e.getStatus()==EnrollmentStatus.ENROLLED || e.getStatus()==EnrollmentStatus.WAITLISTED)).findFirst();
        if (opt.isEmpty()) return "Not currently enrolled/waitlisted";
        Enrollment e = opt.get();
        e.dropOrWithdraw(LocalDate.now());
        e.getCourse().drop(s);
        return "Dropped/Withdrawn from " + courseCode;
    }

    // ---- Reports ----
    public String generateSystemReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== System Report ===\n");
        sb.append("Students: ").append(students.size()).append(" | Courses: ").append(courses.size()).append("\n\n");
        for (Course c : courses) {
            sb.append(c).append(" | Enrolled=").append(c.getEnrolledStudents().size())
                    .append(" | Waitlist=").append(c.getWaitlist().size()).append("\n");
        }
        sb.append("\nAcademic Standing Summary:\n");
        Map<AcademicStanding, Long> map = students.stream().collect(Collectors.groupingBy(Student::getAcademicStanding, Collectors.counting()));
        for (AcademicStanding as : AcademicStanding.values()) {
            sb.append(" - ").append(as).append(": ").append(map.getOrDefault(as, 0L)).append("\n");
        }
        return sb.toString();
    }

    public List<Student> getStudents() { return Collections.unmodifiableList(students); }
    public List<Course> getCourses() { return Collections.unmodifiableList(courses); }

    // ---- Persistence ----
    public void saveToFile(String filePath) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(filePath))) {
            oos.writeObject(this);
        }
    }

    public static StudentManagementSystem loadFromFile(String filePath) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(filePath))) {
            Object obj = ois.readObject();
            return (StudentManagementSystem) obj;
        }
    }

    // ====== Utility helpers ======
    private static String requireNonBlank(String s, String field) {
        if (s == null || s.trim().isEmpty()) throw new IllegalArgumentException(field + " must not be blank");
        return s.trim();
    }

    private static String requirePattern(String s, String regex, String field) {
        if (s == null || !s.matches(regex)) throw new IllegalArgumentException("Invalid " + field);
        return s;
    }

    private static int requireRange(int v, int min, int max, String field) {
        if (v < min || v > max) throw new IllegalArgumentException(field + " must be between " + min + " and " + max);
        return v;
    }

    private static void requireDay(String day) {
        Set<String> days = Set.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
        if (day == null || !days.contains(day.toUpperCase())) throw new IllegalArgumentException("Invalid day (MON..SUN)");
    }

    private static <T> void requireUnique(Collection<T> list, T item, java.util.function.Function<T,String> keyFn, String keyName) {
        String key = keyFn.apply(item);
        boolean exists = list.stream().map(keyFn).anyMatch(key::equals);
        if (exists) throw new IllegalArgumentException("Duplicate " + keyName + ": " + key);
    }

    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }
    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    // ====== Demo main (simple scenario) ======
    public static void main(String[] args) throws Exception {
        StudentManagementSystem sms = new StudentManagementSystem();

        // Create courses and schedules
        Course cs101 = new Course("CS101", "Intro to CS", 3, "Dr. Ada", 2);
        cs101.setScheduleSlot("MON", 9);
        cs101.setScheduleSlot("WED", 9);
        Course ma101 = new Course("MA101", "Calculus I", 4, "Dr. Gauss", 3);
        ma101.setScheduleSlot("TUE", 10);
        ma101.setScheduleSlot("THU", 10);
        Course cs201 = new Course("CS201", "Data Structures", 3, "Dr. Knuth", 2);
        cs201.setScheduleSlot("MON", 9); // conflict with CS101
        cs201.setScheduleSlot("WED", 11);

        sms.addCourse(cs101);
        sms.addCourse(ma101);
        sms.addCourse(cs201);

        // Prerequisite: CS201 requires CS101
        sms.setPrerequisites("CS201", List.of("CS101"));

        // Students
        Student s1 = new Student("S00001", "Minh", "Nguyen", LocalDate.of(2000,1,1), "minh@example.com", "+84901234567",
                new Address("1 Main", "Hanoi", "HN", "100000", "VN"));
        Student s2 = new Student("S00002", "Linh", "Tran", LocalDate.of(2001,5,20), "linh@example.com", "+84909876543",
                new Address("2 Blue", "Danang", "DN", "550000", "VN"));
        Student s3 = new Student("S00003", "An", "Pham", LocalDate.of(1999,9,9), "an@example.com", "+84903334444",
                new Address("3 Green", "Saigon", "HCM", "700000", "VN"));

        sms.addStudent(s1);
        sms.addStudent(s2);
        sms.addStudent(s3);

        // Register
        System.out.println(sms.register("S00001", "CS101")); // Enrolled
        System.out.println(sms.register("S00002", "CS101")); // Enrolled (cap 2)
        System.out.println(sms.register("S00003", "CS101")); // Waitlisted
        System.out.println(sms.register("S00001", "MA101")); // Enrolled
        System.out.println(sms.register("S00001", "CS201")); // Missing prerequisite

        // Attendance + scores for s1 in CS101
        Enrollment e1 = s1.getEnrollments().stream().filter(e -> e.getCourse().getCourseCode().equals("CS101")).findFirst().get();
        for (int i=0;i<10;i++) e1.markAttendance(i%2==0); // 5/10 present => 50%
        e1.setComponentScore("Midterm", 80);
        e1.setComponentScore("Final", 90);
        e1.setComponentScore("Assignments", 85);
        e1.calculateFinalGrade();
        e1.complete();

        // Now s1 can take CS201 (prereq satisfied), but schedule conflict with CS101 is gone (completed), okay
        System.out.println(sms.register("S00001", "CS201"));

        // Drop s2 from CS101 -> promote s3 from waitlist
        System.out.println(sms.drop("S00002", "CS101"));

        // Complete s3 CS101 quickly
        Enrollment e3 = s3.getEnrollments().stream().filter(e -> e.getCourse().getCourseCode().equals("CS101")).findFirst().get();
        for (int i=0;i<8;i++) e3.markAttendance(true);
        e3.setComponentScore("Midterm", 92);
        e3.setComponentScore("Final", 95);
        e3.setComponentScore("Assignments", 90);
        e3.calculateFinalGrade();
        e3.complete();

        // Transcript + reports
        System.out.println("\n--- Transcript S00001 ---\n" + s1.generateTranscript());
        System.out.println("Scholarship S00001? " + s1.isScholarshipEligible());
        System.out.println("\n" + sms.generateSystemReport());

        // Graduation audit (example: need 6 credits including CS101)
        System.out.println("S00003 graduated? " + s3.checkGraduation(Set.of("CS101"), 3));

        // Persist and reload
        String path = "sms.data";
        sms.saveToFile(path);
        StudentManagementSystem loaded = StudentManagementSystem.loadFromFile(path);
        System.out.println("Loaded system has " + loaded.getStudents().size() + " students and " + loaded.getCourses().size() + " courses.");
        System.out.println("Done. Timestamp: " + DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(LocalDateTime.now()));
    }
}
