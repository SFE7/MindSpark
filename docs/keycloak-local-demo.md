# Keycloak local demo accounts

These accounts and passwords are intentionally committed only to support the
local Docker/Postman demo. They are public, disposable development credentials;
never reuse them outside a local development environment.

| Username | Password (local demo only) | Realm role |
|---|---|---|
| `superadmin` | `MindSpark-Local-SuperAdmin-2026!` | `super-admin` |
| `admin` | `MindSpark-Local-Admin-2026!` | `admin` |
| `user` | `MindSpark-Local-User-2026!` | `user` |

The `postman` client is public and enables the Resource Owner Password
Credentials grant for local testing only. It is separate from the `frontend`
client. Spring services read realm roles from `realm_access.roles` and map them
to `ROLE_*` authorities; the realm's default `roles` client scope supplies that
claim.

To re-import this realm, stop `keycloak` and `keycloak-db`, remove only the
`mindspark_keycloak_db_data` Docker volume, then start those two services again.
This permanently removes the existing local Keycloak database contents.
