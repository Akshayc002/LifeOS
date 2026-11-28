# Backup and Restore Guide

LifeOS uses **PostgreSQL** as the authoritative database for structured data and **S3-compatible object storage** (MinIO locally) for uploaded files.

> [!IMPORTANT]
> Backup automation and Google Drive selected-folder backups will be expanded in Phases 2 and 4. Always verify a backup by testing restore into a clean environment before relying on it.

## Manual Database Backup (Local Docker)

```powershell
docker exec lifeos-postgres pg_dump -U lifeos -Fc lifeos > lifeos_backup_$(Get-Date -Format yyyyMMdd_HHmmss).dump
```

## Manual Database Restore (Local Docker)

```powershell
docker exec -i lifeos-postgres pg_restore -U lifeos -d lifeos --clean --if-exists < lifeos_backup_YYYYMMDD_HHMMSS.dump
```

## Object Storage Backup

Mirror or snapshot the `lifeos-files` MinIO bucket (`infra/docker-compose.yml` volume `lifeos_minio_data`) alongside database dumps so file references in `stored_files` remain consistent.
