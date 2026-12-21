-- Indexes on the tables that keep growing (#157).

-- The email digest query: notifications not yet emailed and still open.
create index notification_email_pending on notification (created_at)
    where emailed_at is null and resolved_at is null;

-- The Telegram sending query: notifications not yet sent and still open.
create index notification_telegram_pending on notification (created_at)
    where telegramed_at is null and resolved_at is null;

-- PipelineRunRepository.judgedQuestions: the runs of one person, newest first.
create index pipeline_run_started_by on pipeline_run (started_by, finished_at desc);

-- The nightly retention delete by age.
create index usage_record_at on usage_record (at);
