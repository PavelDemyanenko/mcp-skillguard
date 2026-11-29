# Destructive SQL operations procedure

1. Identify the operation type: DROP / TRUNCATE / mass DELETE.
2. Verify a recent backup exists (see references/backup-checklist.md).
3. Estimate the number of affected rows and cascading dependencies.
4. Execute only inside a transaction that can be rolled back.
5. Record the operation in the audit log.