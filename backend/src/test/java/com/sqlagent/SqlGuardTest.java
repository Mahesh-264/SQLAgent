package com.sqlagent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SqlGuardTest {
    @Test void validQueries(){
        for(String query:new String[]{
            "SELECT * FROM employees;",
            "SELECT e.employee_name,d.department_name FROM employees e JOIN departments d ON e.department_id=d.department_id",
            "SELECT MAX(salary) FROM employees WHERE salary < (SELECT MAX(salary) FROM employees)",
            "SELECT department_id,COUNT(*) AS total FROM employees GROUP BY department_id",
            "SELECT * FROM projects WHERE status='IN_PROGRESS'"
        }) assertDoesNotThrow(()->SqlGuard.validate(query),query);
    }
    @Test void dangerousQueries(){
        for(String query:new String[]{
            "DELETE FROM employees","SELECT * FROM employees; DROP TABLE employees",
            "SELECT * FROM sqlagent_db.users","SELECT * FROM users","SELECT * FROM information_schema.tables",
            "SELECT SLEEP(10) FROM employees","SELECT * FROM employees INTO OUTFILE '/tmp/x'",
            "SELECT * FROM employees FOR UPDATE","SELECT * FROM employees /*!50000 INTO OUTFILE '/tmp/x' */",
            "SELECT @@version FROM employees","SELECT LOAD_FILE('/etc/passwd') FROM employees",
            "SELECT evil() FROM employees","SELECT * FROM employees UNION SELECT * FROM users",
            "SELECT * FROM employees WHERE employee_name='x' -- comment","SELECT 1"
        }) assertThrows(ApiException.class,()->SqlGuard.validate(query),query);
    }
    @Test void templates(){
        for(String question:new String[]{"Show all employees","Show the top 5 highest-paid employees","Find the second highest distinct salary","Count employees in each department","Show employees with their department names","Find departments with an average salary above 60000","Show employees working on multiple projects","Find employees not assigned to any project","Find the top three highest-paid employees","Calculate the total salary of each department","Find employees hired after 2023","Show employees earning above 60000","Show projects in progress"})
            assertDoesNotThrow(()->SqlGuard.validate(DemoGenerator.generate(question).sql()),question);
    }
}
