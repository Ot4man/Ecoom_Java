# Local authentication

Set `JWT_PRIVATE_KEY` and `JWT_PUBLIC_KEY` to external PEM resource locations such as `file:/run/secrets/ekoome-private.pem` and `file:/run/secrets/ekoome-public.pem`. Use a matching RSA pair of at least 2048 bits with a PKCS#8 private key and an X.509 public key. For local use, generate the pair once in a directory outside the repository and restrict private-key access.

```sh
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out ekoome-private.pem
openssl pkey -in ekoome-private.pem -pubout -out ekoome-public.pem
```

`JWT_ISSUER` and `JWT_AUDIENCE` override the default issuer and audience. Access tokens last up to 15 minutes. Each refresh session has a fixed maximum lifetime of seven days.

| Endpoint | JSON body | Result |
| --- | --- | --- |
| `POST /api/auth/register` | firstName, lastName, email, password, optional phone | 201 with user profile |
| `POST /api/auth/login` | email, password | 200 with access and refresh tokens |
| `POST /api/auth/refresh` | refreshToken | 200 with replacement tokens |
| `POST /api/auth/logout` | refreshToken | 204 after revoking the session |

Send these requests with `Content-Type: application/json`. Present the access token as an Authorization bearer header on protected requests. Clients should serialize refresh attempts per session and replace the saved token after each success. Presenting a consumed token revokes the session, including access tokens from the session.

Registration currently activates accounts immediately while leaving email verification false. Before exposing registration publicly, implement email verification and abuse controls. Enforce shared rate limits at the ingress or gateway for registration, login, and refresh. For login, combine source-based limits with an account-keyed limit on normalized identifiers and generic failure responses. Use HTTPS, avoid logging request and response bodies on authentication routes, and keep refresh tokens out of browser local storage when designing the frontend. If refresh credentials are later moved into cookies, revisit CSRF protection.

Retain consumed token hashes through session expiry so replay detection still works. A deployment should schedule deletion of expired sessions, which cascades to their token hashes. Plan coordinated signing-key changes because this configuration accepts a single public key.

Tenant authorization reads current permissions from the service layer. Controllers should derive the actor UUID through CurrentUserProvider.
