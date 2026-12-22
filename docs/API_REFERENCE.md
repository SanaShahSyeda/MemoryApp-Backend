# API Reference

This file contains the main HTTP endpoints exposed by the MemoryApp backend. It was moved out of the top-level `README.md` to keep the README concise.

## Overview

All endpoints are prefixed with `/api/v1`.

- Authentication uses JWT (Bearer token)
- Protected endpoints require: `Authorization: Bearer <access_token>`
- Pagination parameters follow `page` and `limit`
- Request and response bodies are JSON unless stated otherwise


**Auth** (`/api/v1/auth`)


| Method | Path                    | Description                                                                               | Auth |
| ------ | ----------------------- | ----------------------------------------------------------------------------------------- | ---- |
| POST   | `/api/v1/auth/register` | Register a new user (body: `RegisterDTO`)                                                 | No   |
| POST   | `/api/v1/auth/login`    | Login and receive access + refresh tokens (body: `LoginDTO`)                              | No   |
| POST   | `/api/v1/auth/refresh`  | Exchange a refresh token for a new access + refresh pair (body: `RefreshTokenRequestDTO`) | No   |
| POST   | `/api/v1/auth/logout`          | Logout the currently authenticated user; returns `LogoutResponseDTO` (`message`, `user` as `UserDTO`) | Yes  |
| POST   | `/api/v1/auth/forgot-password` | Request a password reset token (body: `ForgotPasswordRequestDTO`); returns generic message | No   |
| POST   | `/api/v1/auth/reset-password`  | Reset password with single-use token (body: `ResetPasswordRequestDTO`); revokes sessions   | No   |


> [!Note]
> Access tokens are short-lived. Logout invalidates the refresh token server-side.


**Boards** (`/api/v1/boards`)

| Method | Path                         | Description                            | Auth | Notes                  |
| ------ | ---------------------------- | -------------------------------------- | ---- | ---------------------- |
| POST   | `/api/v1/boards/create`      | Create a board                         | Yes  | `multipart/form-data`  |
| PATCH  | `/api/v1/boards/update/{id}` | Update a board                         | Yes  | `multipart/form-data`  |
| DELETE | `/api/v1/boards/delete/{id}` | Delete a board                         | Yes  | -                      |
| GET    | `/api/v1/boards/all`         | List boards for the authenticated user | Yes  | Query: `page`, `limit` |
| GET    | `/api/v1/boards/{id}`        | Get a board by id                      | Yes  | -                      |

**Memories** (`/api/v1/memories`)

| Method | Path                                           | Description                | Auth | Notes                                    |
| ------ | ---------------------------------------------- | -------------------------- | ---- | ---------------------------------------- |
| POST   | `/api/v1/memories/create/{boardId}`            | Create a memory on a board | Yes  | `multipart/form-data` (use `mediaFiles`) |
| PATCH  | `/api/v1/memories/update/{boardId}/{memoryId}` | Update a memory            | Yes  | `multipart/form-data`                    |
| GET    | `/api/v1/memories/board/all/{id}`              | List memories of a board   | Yes  | Query: `page`, `limit`                   |
| GET    | `/api/v1/memories/{id}`                        | Get a memory by id         | Yes  | -                                        |
| DELETE | `/api/v1/memories/delete/{id}`                 | Delete a memory            | Yes  | -                                        |

**Tags** (`/api/v1/tags`)

| Method | Path                       | Description                         | Auth | Notes                |
| ------ | -------------------------- | ----------------------------------- |------| -------------------- |
| POST   | `/api/v1/tags/create`      | Create a tag (body: `CreateTagDTO`) | Yes  | Body: `CreateTagDTO` |
| PUT    | `/api/v1/tags/update/{id}` | Update a tag (body: `UpdateTagDTO`) | Yes  | Body: `UpdateTagDTO` |
| GET    | `/api/v1/tags/{id}`        | Get a tag by id                     | Yes  | -                    |
| GET    | `/api/v1/tags/all`         | List tags for the authenticated user| Yes  | -                    |
| DELETE | `/api/v1/tags/delete/{id}` | Delete a tag                        | Yes  | -                    |

**Users** (`/api/v1/users`)

| Method | Path                       | Description                             | Auth | Notes                                                                                                                                                                                                        |
| ------ | -------------------------- | --------------------------------------- | ---- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| GET    | `/api/v1/users/me`         | Get the authenticated user's profile    | Yes  | Returns `UserDTO` (`email`, `avatarUrl`, `createdAt`, `updatedAt`).                                                                                                                                          |
| PUT    | `/api/v1/users/profile`    | Update the authenticated user's profile | Yes  | `multipart/form-data`; form fields: `avatar` (file, optional), `removeAvatar` (boolean). Returns `UserDTO` (`email`, `avatarUrl`, `createdAt`, `updatedAt`). Include `Authorization: Bearer <token>` header. |
| PATCH  | `/api/v1/users/me/email`   | Update the authenticated user's email   | Yes  | JSON body: `UpdateEmailDTO` (`newEmail`, `currentPassword`). Issues a fresh `LoginResponseDTO` (`token`, `refreshToken`, `user`) because the JWT subject is the email.                                       |
| PATCH  | `/api/v1/users/me/password`| Update the authenticated user's password| Yes  | JSON body: `UpdatePasswordDTO` (`currentPassword`, `newPassword`). Revokes refresh tokens and returns `MessageResponseDTO`.                                                                                  |
| DELETE | `/api/v1/users/me`         | Delete the authenticated user's account | Yes  | JSON body: `DeleteAccountDTO` (`currentPassword`). Cascades related DB records, performs best-effort Cloudinary cleanup, and returns `DeleteResponseDTO<UserDTO>`.                                           |


> [!Note]
> Some endpoints use action-based paths (`/create`, `/update`)
> instead of pure REST-style routes. This reflects an early
> design choice and may be refactored in future iterations.


## Postman Collection

A ready-to-use Postman collection is available with example requests and responses:

[🔗 Memory App Collection](https://www.postman.com/syedasanashah/workspace/my-workspace/collection/29239196-8c01f643-fe4b-4a8f-bfbf-cf3a040f1a10?action=share&creator=29239196)