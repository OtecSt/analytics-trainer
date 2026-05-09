CREATE INDEX idx_users_total_score        ON users(total_score DESC);
CREATE INDEX idx_trainers_position        ON trainers(position);
CREATE INDEX idx_tasks_trainer_id         ON tasks(trainer_id);
CREATE INDEX idx_task_options_task_id     ON task_options(task_id);
CREATE INDEX idx_attempts_user_id         ON attempts(user_id);
CREATE INDEX idx_attempts_task_id         ON attempts(task_id);
CREATE INDEX idx_attempts_user_task       ON attempts(user_id, task_id, score DESC);
CREATE INDEX idx_attempts_created_at      ON attempts(created_at DESC);
CREATE INDEX idx_user_task_progress_user  ON user_task_progress(user_id);
