package com.example.fafsa.edits.rules;

import com.example.fafsa.edits.model.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.function.UnaryOperator;

/** Test fixtures. Starts from the valid sample application and lets tests tweak one part. */
final class Apps {

    static final RuleContext CTX = new RuleContext(LocalDate.of(2025, 6, 1));

    private Apps() {}

    static Application valid() {
        return new Application(
                new StudentInfo("Jane", "Smith", "123456789", LocalDate.of(2003, 5, 15)),
                DependencyStatus.DEPENDENT, MaritalStatus.SINGLE, null,
                new Household(4, 1),
                new Income(BigDecimal.valueOf(5000), BigDecimal.valueOf(65000)),
                "CA");
    }

    static Application with(UnaryOperator<Builder> change) {
        return change.apply(new Builder(valid())).build();
    }

    static final class Builder {
        StudentInfo student; DependencyStatus dep; MaritalStatus mar; SpouseInfo spouse;
        Household household; Income income; String state;

        Builder(Application a) {
            student = a.studentInfo(); dep = a.dependencyStatus(); mar = a.maritalStatus();
            spouse = a.spouseInfo(); household = a.household(); income = a.income(); state = a.stateOfResidence();
        }
        Builder student(StudentInfo s) { student = s; return this; }
        Builder dob(LocalDate d) { student = new StudentInfo("Jane", "Smith", student.ssn(), d); return this; }
        Builder ssn(String s) { student = new StudentInfo("Jane", "Smith", s, student.dateOfBirth()); return this; }
        Builder dep(DependencyStatus d) { dep = d; return this; }
        Builder mar(MaritalStatus m) { mar = m; return this; }
        Builder spouse(SpouseInfo s) { spouse = s; return this; }
        Builder household(Household h) { household = h; return this; }
        Builder income(Income i) { income = i; return this; }
        Builder state(String s) { state = s; return this; }
        Application build() { return new Application(student, dep, mar, spouse, household, income, state); }
    }
}
