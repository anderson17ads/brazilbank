-- Spring Batch 6 (Spring Boot 4). Based on migration/6.0/migration-postgresql.sql of spring-batch-core 6.1.1, plus
-- what that script leaves out: the keys of the runs already recorded (as in V31).

-- The keys below are rebuilt from the text of each parameter, which is exactly what Spring Batch hashes only for these
-- types (the ones this project uses: Strings). Stop here, with nothing changed, if another one ever appears.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM BATCH_JOB_EXECUTION_PARAMS
               WHERE IDENTIFYING = 'Y'
                 AND PARAMETER_TYPE NOT IN ('java.lang.String', 'java.lang.Long', 'java.lang.Integer')) THEN
        RAISE EXCEPTION 'Identifying job parameters of another type found: rebuild their keys by hand before upgrading Spring Batch';
    END IF;
END $$;

-- 1. The sequence of job instances got the name of its table
ALTER SEQUENCE BATCH_JOB_SEQ RENAME TO BATCH_JOB_INSTANCE_SEQ;

-- 2. The key of each job instance: an MD5 of its identifying parameters, which is how Spring Batch finds that the
-- same parameters (e.g. the same yield day) already ran. Spring Batch 6 writes each parameter in yet another format
-- (DefaultJobKeyGenerator + JobParameter.toString(), now a record), so the keys of V31 would never match again:
--   5.x: yieldDate={value=2026-12-10, type=class java.lang.String, identifying=true};
--   6.x: JobParameter{name='yieldDate', value=2026-12-10, type=class java.lang.String, identifying=true}
-- Parameter names sorted like Java sorts strings (COLLATE "C"), nothing between parameters. An instance without
-- identifying parameters keeps its key: every version hashes an empty text.
UPDATE BATCH_JOB_INSTANCE i
SET JOB_KEY = k.job_key
FROM (
    SELECT e.JOB_INSTANCE_ID,
           MD5(STRING_AGG(
                   'JobParameter{name=''' || p.PARAMETER_NAME || ''', value=' || COALESCE(p.PARAMETER_VALUE, 'null')
                       || ', type=class ' || p.PARAMETER_TYPE || ', identifying=true}',
                   '' ORDER BY p.PARAMETER_NAME COLLATE "C")) AS job_key
    FROM BATCH_JOB_EXECUTION_PARAMS p
    JOIN BATCH_JOB_EXECUTION e ON e.JOB_EXECUTION_ID = p.JOB_EXECUTION_ID
    WHERE p.IDENTIFYING = 'Y'
      -- every run of an instance has the same identifying parameters: the first run is enough
      AND e.JOB_EXECUTION_ID = (SELECT MIN(first.JOB_EXECUTION_ID) FROM BATCH_JOB_EXECUTION first
                                WHERE first.JOB_INSTANCE_ID = e.JOB_INSTANCE_ID)
    GROUP BY e.JOB_INSTANCE_ID
) k
WHERE i.JOB_INSTANCE_ID = k.JOB_INSTANCE_ID;
