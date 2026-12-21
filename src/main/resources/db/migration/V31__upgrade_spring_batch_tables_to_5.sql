-- Spring Batch 5 (Spring Boot 3) changed the shape of its history tables (V26 has the 4.3 shape).
-- Based on migration/5.0/migration-postgresql.sql of spring-batch-core 5.2.6, plus what that script leaves out:
-- the rows already recorded. Without converting them, Spring Batch 5 cannot read the old runs, and a day that was
-- already paid would no longer be recognized as finished.

-- Parameters of type DATE cannot be converted safely (the 5.x text format is different), and this project never
-- used them. Stop here, with nothing changed, if one ever appears.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM BATCH_JOB_EXECUTION_PARAMS WHERE TYPE_CD = 'DATE') THEN
        RAISE EXCEPTION 'Job parameters of type DATE found: convert them by hand before upgrading Spring Batch';
    END IF;
END $$;

-- 1. Parameters: one text column for every type, and the type as a Java class name (4.x: STRING, LONG, DOUBLE)
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS ALTER COLUMN TYPE_CD TYPE VARCHAR(100);
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS ALTER COLUMN KEY_NAME TYPE VARCHAR(100);
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS ALTER COLUMN STRING_VAL TYPE VARCHAR(2500);

UPDATE BATCH_JOB_EXECUTION_PARAMS SET STRING_VAL = LONG_VAL::TEXT, TYPE_CD = 'java.lang.Long' WHERE TYPE_CD = 'LONG';
UPDATE BATCH_JOB_EXECUTION_PARAMS SET STRING_VAL = DOUBLE_VAL::TEXT, TYPE_CD = 'java.lang.Double' WHERE TYPE_CD = 'DOUBLE';
UPDATE BATCH_JOB_EXECUTION_PARAMS SET TYPE_CD = 'java.lang.String' WHERE TYPE_CD = 'STRING';

ALTER TABLE BATCH_JOB_EXECUTION_PARAMS DROP COLUMN DATE_VAL;
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS DROP COLUMN LONG_VAL;
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS DROP COLUMN DOUBLE_VAL;
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS RENAME TYPE_CD TO PARAMETER_TYPE;
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS RENAME KEY_NAME TO PARAMETER_NAME;
ALTER TABLE BATCH_JOB_EXECUTION_PARAMS RENAME STRING_VAL TO PARAMETER_VALUE;

-- 2. Steps: a creation time, and a start time that is empty until the step starts. Old steps were created when they
-- started.
ALTER TABLE BATCH_STEP_EXECUTION ADD CREATE_TIME TIMESTAMP;
UPDATE BATCH_STEP_EXECUTION SET CREATE_TIME = START_TIME;
ALTER TABLE BATCH_STEP_EXECUTION ALTER COLUMN CREATE_TIME SET NOT NULL;
ALTER TABLE BATCH_STEP_EXECUTION ALTER COLUMN START_TIME DROP NOT NULL;

-- 3. A column 5.x no longer has (always empty here)
ALTER TABLE BATCH_JOB_EXECUTION DROP COLUMN JOB_CONFIGURATION_LOCATION;

-- 4. The key of each job instance: an MD5 of its identifying parameters, which is how Spring Batch finds that the
-- same parameters (e.g. the same yield day) already ran. 5.x writes each parameter in a new format
-- (DefaultJobKeyGenerator + JobParameter.toString()), so keys made by 4.x would never match again:
--   4.x: yieldDate=2026-12-10;
--   5.x: yieldDate={value=2026-12-10, type=class java.lang.String, identifying=true};
-- Parameter names sorted like Java sorts strings (COLLATE "C"). An instance without identifying parameters keeps
-- its key: both versions hash an empty text.
UPDATE BATCH_JOB_INSTANCE i
SET JOB_KEY = k.job_key
FROM (
    SELECT e.JOB_INSTANCE_ID,
           MD5(STRING_AGG(
                   p.PARAMETER_NAME || '={value=' || COALESCE(p.PARAMETER_VALUE, 'null')
                       || ', type=class ' || p.PARAMETER_TYPE || ', identifying=true};',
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
