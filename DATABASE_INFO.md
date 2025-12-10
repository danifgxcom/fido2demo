# Database Configuration

## Current Setup

This application now uses **H2 database with file-based persistence** instead of in-memory.

### Key Changes

- **Database Type**: H2 (file-based)
- **Location**: `./data/fido2demo.mv.db`
- **Persistence**: Data survives application restarts ✅
- **Auto-create**: Database file is created automatically on first run

### Configuration Details

```properties
# Production (application.properties)
spring.datasource.url=jdbc:h2:file:./data/fido2demo;AUTO_SERVER=TRUE;DB_CLOSE_ON_EXIT=FALSE
spring.jpa.hibernate.ddl-auto=update

# Test (application-test.properties)
spring.datasource.url=jdbc:h2:mem:testdb
spring.jpa.hibernate.ddl-auto=create-drop
```

### How It Works

1. **First Run**:
   - Creates `./data/` directory
   - Creates `fido2demo.mv.db` file
   - Initializes database schema

2. **Subsequent Runs**:
   - Connects to existing database
   - Preserves all registered users and FIDO2 credentials
   - Updates schema if model changes (using `ddl-auto=update`)

3. **Tests**:
   - Use separate in-memory database
   - Clean state for each test run
   - Don't interfere with production data

### Accessing the Database

#### H2 Console (Web UI)

1. **Navigate to**: http://localhost:8081/h2-console

2. **IMPORTANT**: The login form may show an old URL like `jdbc:h2:~/test`. You need to change it!

3. **Use these exact settings**:
   - **Driver Class**: `org.h2.Driver` (should be pre-selected)
   - **JDBC URL**: `jdbc:h2:file:./data/fido2demo` ← **Change this manually!**
   - **User Name**: `sa`
   - **Password**: (leave empty - don't type anything)

4. Click **"Connect"**

5. Once connected, you'll see the database structure on the left panel:
   - **CREDENTIALS** table: All registered FIDO2 credentials
   - You can run SQL queries in the main panel

**Troubleshooting**:
- If you see "Database not found" error, check that the JDBC URL is exactly `jdbc:h2:file:./data/fido2demo`
- Clear browser cache/cookies for localhost:8081 if old URLs persist
- The H2 Console saves your last connection URL - always verify it before connecting

#### Useful SQL Queries

Once connected to H2 Console, you can run these queries:

```sql
-- View all registered credentials
SELECT * FROM CREDENTIALS;

-- View credentials for a specific user
SELECT * FROM CREDENTIALS WHERE USERNAME = 'your-username';

-- Check credential details with device info
SELECT
    USERNAME,
    DISPLAY_NAME,
    DEVICE_NAME,
    DEVICE_VENDOR,
    CREATED_AT,
    LAST_USED_AT,
    SIGNATURE_COUNT,
    DISCOVERABLE,
    SUSPICIOUS_ACTIVITY
FROM CREDENTIALS;

-- Find credentials that haven't been used recently
SELECT USERNAME, DEVICE_NAME, LAST_USED_AT
FROM CREDENTIALS
WHERE LAST_USED_AT < CURRENT_TIMESTAMP - INTERVAL '30' DAY;

-- Check for suspicious activity
SELECT * FROM CREDENTIALS WHERE SUSPICIOUS_ACTIVITY = TRUE;

-- Count credentials per user
SELECT USERNAME, COUNT(*) AS CREDENTIAL_COUNT
FROM CREDENTIALS
GROUP BY USERNAME;
```

#### Database Files

The database consists of these files in the `./data/` directory:
- `fido2demo.mv.db` - Main database file
- `fido2demo.trace.db` - Trace/debug information (if enabled)

**Note**: These files are in `.gitignore` and won't be committed to version control.

### Resetting the Database

If you need to start fresh:

```bash
# Stop the application first
rm -rf ./data/

# Restart the application
# A new empty database will be created
```

### Production Considerations

For production deployment, consider:

1. **PostgreSQL or MySQL**: Replace H2 with a production-grade database
2. **Backups**: Implement regular database backups
3. **Security**: Use strong passwords and restrict access
4. **Monitoring**: Set up database monitoring and alerting

### Upgrading to Production Database (Future)

To switch to PostgreSQL:

```properties
# Add dependency to pom.xml
<dependency>
    <groupId>org.postgresql</groupId>
    <artifactId>postgresql</artifactId>
</dependency>

# Update application.properties
spring.datasource.url=jdbc:postgresql://localhost:5432/fido2demo
spring.datasource.username=your_username
spring.datasource.password=your_password
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
```

## FIDO2 Security Considerations

FIDO2 credentials stored in the database include:
- Public keys (safe to store)
- Credential IDs
- User handles
- Signature counters (for replay attack detection)
- Attestation data
- Device metadata

**Important**: Private keys are NEVER stored in the database - they remain on the FIDO2 security key.
