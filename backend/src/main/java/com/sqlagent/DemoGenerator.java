package com.sqlagent;

import java.util.Locale;
import java.util.regex.*;

/** No network calls. This is a deliberately small offline template engine, not a language model. */
final class DemoGenerator {
    record Draft(String sql,String explanation) {}
    static Draft generate(String question) {
        String q=question.toLowerCase(Locale.ROOT).strip().replaceAll("[₹,?!.]","").replaceAll("\\s+"," ");
        if(q.matches(".*(?:delete|drop|truncate|update|insert|alter|remove|modify|change|grant|password|secret).*"))
            throw new ApiException(422,"Only read-only business questions are supported.");
        if(q.contains("second highest") && q.contains("salary"))
            return draft("SELECT MAX(salary) AS second_highest_salary FROM employees WHERE salary < (SELECT MAX(salary) FROM employees)","Finds the second highest distinct salary.");
        if(q.contains("average") && (q.contains("department")||q.contains("dept"))){
            var m=Pattern.compile("(?:above|over|greater than|more than) (\\d+)").matcher(q);
            String base="SELECT d.department_name, ROUND(AVG(e.salary), 2) AS average_salary FROM departments d JOIN employees e ON d.department_id=e.department_id GROUP BY d.department_id, d.department_name";
            if(m.find())base+=" HAVING AVG(e.salary) > "+m.group(1);
            return draft(base+" ORDER BY average_salary DESC","Groups employees by department and calculates the average salary.");
        }
        if((q.contains("total salary")||q.contains("sum of salaries"))&&q.contains("department"))
            return draft("SELECT d.department_name, SUM(e.salary) AS total_salary FROM departments d JOIN employees e ON e.department_id=d.department_id GROUP BY d.department_id, d.department_name ORDER BY total_salary DESC","Sums salaries by department.");
        if(q.contains("average")&&q.contains("salary")) return draft("SELECT ROUND(AVG(salary),2) AS average_salary FROM employees","Calculates the average employee salary.");
        if(q.contains("department")&&(q.contains("count")||q.contains("how many")||q.contains("number of")||q.contains("headcount")))
            return draft("SELECT d.department_name, COUNT(e.employee_id) AS employee_count FROM departments d LEFT JOIN employees e ON e.department_id=d.department_id GROUP BY d.department_id,d.department_name ORDER BY employee_count DESC","Counts employees in each department, including empty departments.");
        if(q.contains("not assigned")||q.contains("without a project")||q.contains("no project"))
            return draft("SELECT e.employee_name FROM employees e LEFT JOIN employee_projects ep ON e.employee_id=ep.employee_id WHERE ep.employee_id IS NULL","Finds employees without project assignments.");
        if(q.contains("multiple project")||q.contains("more than one project"))
            return draft("SELECT e.employee_name, COUNT(ep.project_id) AS project_count FROM employees e JOIN employee_projects ep ON e.employee_id=ep.employee_id GROUP BY e.employee_id,e.employee_name HAVING COUNT(ep.project_id)>1","Finds employees assigned to more than one project.");
        var top=Pattern.compile("top (\\d+|three|five|ten)").matcher(q);
        if(top.find()&&(q.contains("salary")||q.contains("paid")||q.contains("earning"))){
            int n=switch(top.group(1)){case "three"->3;case "five"->5;case "ten"->10;default->(int)Math.min(200,Long.parseLong(top.group(1).substring(0,Math.min(top.group(1).length(),9))));};
            return draft("SELECT employee_name, salary FROM employees ORDER BY salary DESC,employee_id LIMIT "+Math.max(1,n),"Ranks employees by salary and returns the requested top records.");
        }
        if(q.contains("highest")&&(q.contains("salary")||q.contains("paid"))) return draft("SELECT employee_name,salary FROM employees WHERE salary = (SELECT MAX(salary) FROM employees)","Returns the highest-paid employee(s), including ties.");
        if(q.contains("lowest")&&(q.contains("salary")||q.contains("paid"))) return draft("SELECT employee_name,salary FROM employees WHERE salary = (SELECT MIN(salary) FROM employees)","Returns the lowest-paid employee(s), including ties.");
        var salary=Pattern.compile("(?:above|over|greater than|more than|below|under|less than) (\\d+)").matcher(q);
        if((q.contains("salary")||q.contains("earning")||q.contains("earn"))&&salary.find()){
            String direction=salary.group().matches("^(below|under|less than).*")?"<":">";
            return draft("SELECT employee_name,salary FROM employees WHERE salary "+direction+" "+salary.group(1)+" ORDER BY salary DESC","Filters employees using the requested salary threshold.");
        }
        var year=Pattern.compile("hired after (20\\d{2})").matcher(q);
        if(year.find()) return draft("SELECT employee_name,hire_date FROM employees WHERE hire_date > '"+year.group(1)+"-12-31' ORDER BY hire_date","Finds employees hired after the end of the specified year.");
        if(q.contains("employees")&&q.contains("department names")) return draft("SELECT e.employee_name,d.department_name,e.job_title FROM employees e JOIN departments d ON e.department_id=d.department_id ORDER BY e.employee_name","Joins employees with their department names.");
        if(q.matches(".*(?:count|how many|number of|total number of).*employees.*"))return draft("SELECT COUNT(*) AS employee_count FROM employees","Counts employee records.");
        if(q.contains("projects")&&(q.contains("in progress")||q.contains("ongoing")))return draft("SELECT project_name,budget,status FROM projects WHERE status='IN_PROGRESS' ORDER BY budget DESC","Shows ongoing projects.");
        if(q.contains("projects")&&q.contains("completed"))return draft("SELECT project_name,budget,status FROM projects WHERE status='COMPLETED'","Shows completed projects.");
        if(q.matches("(show|list|display|get) (all )?projects"))return draft("SELECT * FROM projects ORDER BY project_id","Lists the sample projects.");
        if(q.matches("(show|list|display|get) (all )?departments"))return draft("SELECT * FROM departments ORDER BY department_id","Lists the sample departments.");
        if(q.matches("(show|list|display|get) (all )?employees"))return draft("SELECT * FROM employees ORDER BY employee_id","Lists the sample employee records.");
        throw new ApiException(422,"Demo mode supports the sample questions and common salary, count, department and project queries. Select an example or enable Gemini for broader natural-language support.");
    }
    private static Draft draft(String s,String e){return new Draft(s,e);}
}
