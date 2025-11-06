End-User Management Service (Spring Boot 3.2, PostgreSQL, JWT, 2FA)

1. Overview and Key Features

This project delivers a production-ready, security-first backend system focusing on end-user authentication and auditing, built using Spring Boot 3.2.

Core Requirements Implemented:

Stateless Authentication: Implemented using JWT (JSON Web Tokens).

Multi-Factor Authentication (2FA): Support for GAuth/TOTP setup and enforcement during login.

Email Verification (OTP): Users must verify their email with an OTP before logging in.

Scheduled Inactivity Logout: A scheduled task runs every 60 seconds to automatically delete sessions inactive for 30 minutes and archive them in the session_history table.

Request Auditing: A high-priority filter logs every incoming API request/response cycle into the request_log table, recording path, status code, and response time.

Containerization: Runnable via a single docker compose up command.

2. Setup and Installation

Prerequisites

Docker and Docker Compose (v2.x) installed.

cURL or Postman for API testing.

Deployment (Single Command)

Build and Start: Run this command in the project root directory. This builds the Spring Boot JAR (multi-stage Docker build) and starts the PostgreSQL container, waiting for DB readiness.

docker compose up --build -d


Verify Status: The application should be accessible on port 8080.

docker compose ps


(Both db and app containers should show status 'running' and 'healthy'.)

3. API Testing: Step-by-Step Execution Guide

The following steps verify every security policy, audit feature, and the custom logout flows. You must run these in order on a freshly started database.

Initial Credentials (Used for Testing)

Role

Username

Password

Email

Test User

testuser

Password123!

test@example.com

Admin User

adminUser

Password@123!

admin@example.com

Phase I: User Creation and Verification Flow

Step

Endpoint / Method

Command

Expected Status

Verification/Action

1. Signup

POST /api/auth/signup

curl -L 'http://localhost:8080/api/auth/signup' -H 'Content-Type: application/json' --data '{"username": "testuser", "email": "test@example.com", "password": "Password123!"}'

201 Created

User created, unverified.

2. Login (Policy Check)

POST /api/auth/login

curl -L 'http://localhost:8080/api/auth/login' -H 'Content-Type: application/json' --data '{"username": "testuser", "password": "Password123!"}'

403 Forbidden

CRITICAL: Proves email verification policy is enforced.

3. Get OTP

N/A (DB Query)

Retrieve the OTP from the DB using the command provided below.

Returns XXXXXX

Save this 6-digit code.

4. Verify Email

POST /api/auth/verify-email

curl -L 'http://localhost:8080/api/auth/verify-email?email=test@example.com&otp=<OTP>' -X POST

200 OK

User is now is_verified=true.

Phase II: Session, 2FA Enforcement, and Logout

Step

Endpoint / Method

Command

Expected Status

Verification/Action

5. Successful Login

POST /api/auth/login

Run login again.

200 OK

Save the JWT token as {{JWT_TOKEN}}. Active session created.

6. Initiate 2FA Setup

POST /api/profile/2fa/setup

curl -L 'http://localhost:8080/api/profile/2fa/setup' -H "Authorization: Bearer {{JWT_TOKEN}}" -X POST

200 OK

Response contains the secret. Action: Enter the secret into GAuth.

7. Finalize 2FA

POST /api/profile/2fa/verify

Use a live OTP from GAuth.

200 OK

CRITICAL: is_2fa_enabled is set to true.

8. Test Enforcement

POST /api/auth/login

Run login, omitting the otpCode field.

202 Accepted

Proves the multi-stage 2FA requirement works.

9. Final Login

POST /api/auth/login

Run login, adding the current live OTP.

200 OK

Successful secure login. Save this new token ({{FRESH_TOKEN}}).

10. Verify Logout

POST /api/auth/logout

curl -L 'http://localhost:8080/api/auth/logout' -H "Authorization: Bearer {{FRESH_TOKEN}}" -X POST

200 OK

Token is instantly revoked and moved to session_history.

4. Auditing and Metrics Verification

A. Role Elevation (Required for Audit Routes)

To test the secured /api/metrics endpoints, you must elevate the adminUser role via SQL.

Signup adminUser (if not done in Phase I).

SQL Role Injection: Grant the ADMIN role (this proves persistence and role mapping).

docker compose exec db psql -U user_mgmt -d user_mgmt_db -c "
INSERT INTO user_role (user_id, roles) 
VALUES ((SELECT id FROM app_user WHERE username = 'adminUser'), 'ADMIN');"


Login as Admin: Log in one final time as adminUser to get the ADMIN_TOKEN.

B. Audit Log Verification

Run the following command using the ADMIN_TOKEN to prove that the auditing and session history features are working.

API / Verification

Command

OTP Retrieval (Step 3)

OTP=$(docker compose exec -T db psql -U user_mgmt -d user_mgmt_db -t -A -c \"SELECT oc.otp_code                                                     
 FROM otp_code oc
 JOIN app_user u ON u.id = oc.user_id
 WHERE u.email = 'test@example.com' AND oc.purpose = 'VERIFY_EMAIL'
 ORDER BY oc.expiry_time DESC
 LIMIT 1;")
echo "OTP=$OTP"

View Audit Logs (Secured)

curl -L 'http://localhost:8080/api/metrics/logs' -H "Authorization: Bearer {{ADMIN_TOKEN}}"

SQL Audit Data

docker compose exec db psql -U user_mgmt -d user_mgmt_db -c "SELECT http_method, request_path, status_code, response_time_ms, username FROM request_log ORDER BY ts DESC LIMIT 10;"

Session History

docker compose exec db psql -U user_mgmt -d user_mgmt_db -c "SELECT token, invalidation_reason, invalidated_at FROM session_history;"