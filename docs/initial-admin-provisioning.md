# Initial administrator provisioning

Public registration intentionally creates only `USER` accounts. Provision the first administrator through an operational PostgreSQL session after the account has been created and verified by the operator.

## Procedure

1. Connect to the production PostgreSQL database using the approved operator account and a private terminal session. Do not place database credentials in command-line arguments or shell history.
2. Generate a unique, high-entropy password in a trusted password manager. Do not reuse a personal or application password.
3. Generate a BCrypt hash locally with Apache `htpasswd`. The command prompts for the password without putting it in the command line:

   ```bash
   htpasswd -nBC 12 rastro-admin
   ```

   Copy only the value after `rastro-admin:`. Keep both the password and hash out of tickets, chat, logs, source control, and shell history. A BCrypt cost of 12 is the initial operational recommendation; validate it against the production runtime capacity before provisioning.

4. Open an interactive `psql` session using your organization's secure connection method, then enter the values when prompted:

   ```sql
   \prompt 'Name (3-10 characters): ' admin_name
   \prompt 'Last name (3-10 characters): ' admin_last_name
   \prompt 'Email: ' admin_email
   \prompt 'BCrypt hash: ' admin_password_hash

   BEGIN;
   INSERT INTO app_user (id, name, last_name, email, password_hash, role, account_status)
   VALUES (gen_random_uuid(), :'admin_name', :'admin_last_name', :'admin_email',
           :'admin_password_hash', 'ADMIN'::user_role_enum, 'ACTIVE'::account_status_enum)
   RETURNING id, role, account_status;
   COMMIT;
   \unset admin_password_hash
   ```

5. Confirm the returned account is `ADMIN` and `ACTIVE`, then sign in through `POST /api/v1/auth/login`. Remove the temporary hash from clipboard history and securely deliver the password to its administrator.
6. Confirm a USER token receives HTTP 403 from `/api/v1/admin/users` and the provisioned administrator token can access it.

If the insert fails, `ROLLBACK` the transaction and resolve the validation or uniqueness issue before retrying. Never update Flyway history or edit an applied migration to provision an administrator. Subsequent administrator provisioning must use the same controlled operational process; there is no public administrator-creation endpoint.
