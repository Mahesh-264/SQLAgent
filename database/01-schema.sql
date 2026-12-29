CREATE DATABASE IF NOT EXISTS sqlagent_db CHARACTER SET utf8mb4;
USE sqlagent_db;
CREATE TABLE users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  email VARCHAR(190) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE query_history (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  prompt VARCHAR(2000) NOT NULL,
  generated_sql TEXT NOT NULL,
  explanation TEXT NOT NULL,
  source VARCHAR(20) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'GENERATED',
  execution_ms BIGINT,
  favorite BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX ix_history_user (user_id,id),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE DATABASE IF NOT EXISTS company_db CHARACTER SET utf8mb4;
USE company_db;
CREATE TABLE departments (
  department_id INT PRIMARY KEY AUTO_INCREMENT,
  department_name VARCHAR(100) NOT NULL UNIQUE,
  location VARCHAR(100)
);
CREATE TABLE employees (
  employee_id INT PRIMARY KEY AUTO_INCREMENT,
  employee_name VARCHAR(100) NOT NULL,
  department_id INT NOT NULL,
  salary DECIMAL(12,2) NOT NULL,
  hire_date DATE NOT NULL,
  job_title VARCHAR(100),
  FOREIGN KEY (department_id) REFERENCES departments(department_id)
);
CREATE TABLE projects (
  project_id INT PRIMARY KEY AUTO_INCREMENT,
  project_name VARCHAR(150) NOT NULL,
  budget DECIMAL(14,2),
  status ENUM('PENDING','IN_PROGRESS','COMPLETED') DEFAULT 'PENDING'
);
CREATE TABLE employee_projects (
  employee_id INT NOT NULL,
  project_id INT NOT NULL,
  assigned_date DATE,
  PRIMARY KEY (employee_id,project_id),
  FOREIGN KEY (employee_id) REFERENCES employees(employee_id),
  FOREIGN KEY (project_id) REFERENCES projects(project_id)
);
INSERT INTO departments(department_name,location) VALUES
('IT','Hyderabad'),('HR','Bengaluru'),('Finance','Mumbai'),('Marketing','Delhi'),('Operations','Chennai');
INSERT INTO employees(employee_name,department_id,salary,hire_date,job_title) VALUES
('Mahesh',1,75000,'2024-06-10','Developer'),('Rahul',1,65000,'2023-04-15','Developer'),
('Priya',2,55000,'2022-08-20','HR Manager'),('Surya',1,85000,'2021-03-12','Tech Lead'),
('Deepak',3,60000,'2023-07-01','Analyst'),('Vaishnavi',4,58000,'2024-01-15','Executive'),
('Rohith',5,48000,'2024-09-10','Associate'),('Siddhartha',1,95000,'2020-11-25','Architect'),
('Anjali',3,72000,'2022-05-18','Manager'),('Kiran',5,45000,'2025-02-01','Associate');
INSERT INTO projects(project_name,budget,status) VALUES
('AI Assistant',500000,'IN_PROGRESS'),('Payroll System',300000,'COMPLETED'),
('Analytics Dashboard',400000,'IN_PROGRESS'),('CRM Platform',600000,'PENDING');
INSERT INTO employee_projects VALUES
(1,1,'2026-01-10'),(2,1,'2026-01-10'),(4,1,'2026-01-10'),(5,2,'2026-01-12'),
(9,2,'2026-01-12'),(1,3,'2026-02-01'),(8,3,'2026-02-01'),(6,4,'2026-03-01');
