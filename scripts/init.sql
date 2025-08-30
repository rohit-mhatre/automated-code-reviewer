-- Create SonarQube database and user
CREATE DATABASE sonar;
CREATE USER sonar WITH PASSWORD 'sonar_password';
GRANT ALL PRIVILEGES ON DATABASE sonar TO sonar;

-- Create extensions for the main database
\c code_review_db;

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Create indexes for better performance
CREATE INDEX IF NOT EXISTS idx_repositories_name ON repositories(name);
CREATE INDEX IF NOT EXISTS idx_repositories_status ON repositories(status);
CREATE INDEX IF NOT EXISTS idx_pull_requests_repo_status ON pull_requests(repository_id, status);
CREATE INDEX IF NOT EXISTS idx_pull_requests_author ON pull_requests(author_username);
CREATE INDEX IF NOT EXISTS idx_pull_requests_created_at ON pull_requests(created_at);
CREATE INDEX IF NOT EXISTS idx_code_analysis_results_pr ON code_analysis_results(pull_request_id);
CREATE INDEX IF NOT EXISTS idx_code_analysis_results_status ON code_analysis_results(status);
CREATE INDEX IF NOT EXISTS idx_code_metrics_repo_type ON code_metrics(repository_id, metric_type);
CREATE INDEX IF NOT EXISTS idx_code_metrics_date ON code_metrics(measurement_date);
CREATE INDEX IF NOT EXISTS idx_reviewer_assignments_reviewer ON reviewer_assignments(reviewer_id);
CREATE INDEX IF NOT EXISTS idx_reviewer_assignments_status ON reviewer_assignments(review_status);
CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
CREATE INDEX IF NOT EXISTS idx_users_active ON users(is_active);

-- Insert sample data
INSERT INTO users (username, email, full_name, github_id, is_active, current_review_workload, total_reviews_completed) VALUES
('john.doe', 'john.doe@company.com', 'John Doe', 'johndoe', true, 0, 25),
('jane.smith', 'jane.smith@company.com', 'Jane Smith', 'janesmith', true, 0, 18),
('bob.wilson', 'bob.wilson@company.com', 'Bob Wilson', 'bobwilson', true, 0, 32),
('alice.brown', 'alice.brown@company.com', 'Alice Brown', 'alicebrown', true, 0, 14)
ON CONFLICT (username) DO NOTHING;

-- Insert user expertise
INSERT INTO user_expertise (user_id, technology) 
SELECT u.id, tech FROM users u, unnest(ARRAY['Java', 'Spring Boot', 'React']) AS tech 
WHERE u.username = 'john.doe'
ON CONFLICT DO NOTHING;

INSERT INTO user_expertise (user_id, technology) 
SELECT u.id, tech FROM users u, unnest(ARRAY['TypeScript', 'React', 'Node.js']) AS tech 
WHERE u.username = 'jane.smith'
ON CONFLICT DO NOTHING;

INSERT INTO user_expertise (user_id, technology) 
SELECT u.id, tech FROM users u, unnest(ARRAY['Python', 'Docker', 'PostgreSQL']) AS tech 
WHERE u.username = 'bob.wilson'
ON CONFLICT DO NOTHING;

INSERT INTO user_expertise (user_id, technology) 
SELECT u.id, tech FROM users u, unnest(ARRAY['Go', 'Kubernetes', 'MongoDB']) AS tech 
WHERE u.username = 'alice.brown'
ON CONFLICT DO NOTHING;