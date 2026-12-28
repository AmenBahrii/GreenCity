# MS1 — Phase 1 Documentation (`ms1-citizen-complaint`)

This document explains everything built in **Phase 1** of **MS1 (Citizen & Complaint Management)**, from Step 1 to Step 6, based directly on the current source code on branch `yasmine`.

## Overview

- **Service folder:** `Backend/microservices/ms1-citizen-complaint`
- **Base package:** `tn.esprit.greencity.citizen`
- **Port:** `8081` (`server.port=${SERVER_PORT:8081}`)
- **Stack:** Java `17` (`pom.xml`), Spring Boot `3.3.5`, Spring Cloud `2023.0.3`, Spring Data JPA, Bean Validation, springdoc-openapi `2.6.0`
- **No Lombok:** plain Java classes for entities and Java `17` `record`s for DTOs and `ApiError`.
- **Database configuration note (current files on disk):**
  - `src/main/resources/application.properties` currently connects to **PostgreSQL** (`jdbc:postgresql://localhost:5433/greencity_citizen_db`, user `greencity`, password `greencity`) with `spring.jpa.hibernate.ddl-auto=update` and `spring.jpa.open-in-view=false`.
  - `src/main/resources/application-docker.properties` connects to `jdbc:postgresql://postgres-ms1:5432/greencity_citizen_db` with `ddl-auto=update`, Config Server enabled, Eureka enabled, and RabbitMQ enabled (`rabbitmq:5672`, user/password `greencity`).
  - `h2` is still kept in `pom.xml` (`runtime` scope). During Step 1–6 development tests ran against in-memory H2; after Step 6, `application.properties` was updated externally to point to local Docker PostgreSQL on port `5433`.
- **Dependencies kept for later phases:** `spring-boot-starter-amqp`, `spring-cloud-starter-openfeign`, `spring-cloud-starter-config`, `spring-cloud-starter-netflix-eureka-client`, and `spring-cloud-starter-circuitbreaker-resilience4j` (added in `pom.xml`).
- **IDs:** All entities use `Long` with `@GeneratedValue(strategy = GenerationType.IDENTITY)`.
- **Authentication:** every request carries a Keycloak access token (`Authorization: Bearer ...`). It replaced the temporary `X-User-Id` / `X-User-Role` headers of Phase 1. Accounts and tokens: [Keycloak guide](../../../../Documentation/keycloak/README.md).

### Data Model Summary

- **City** (1) → (*) **CitizenProfile**: `@ManyToOne` foreign key `city_id`. Each citizen has one home city.
- **CitizenProfile** ↔ **Complaint**: matched by `keycloakUserId` / `citizenKeycloakId` (Keycloak `sub`), **no JPA foreign key**, matching the dashed link in the class diagram.
- **City** (1) → (*) **Complaint**: `@ManyToOne` foreign key `city_id`. Copied from the citizen's profile when the complaint is created and kept even if the citizen later moves.
- **Complaint** (1) → (*) **ComplaintStatusHistory**: `@OneToMany` with `cascade = ALL, orphanRemoval = true`.
- **Complaint** (1) → (*) **ReportAttachment**: `@OneToMany` with `cascade = ALL, orphanRemoval = true`.

---

## Step 1 — Preparation

### What was built and why
- Set up the foundations shared by every endpoint before adding business features:
  1. Enabled automatic schema updates (`spring.jpa.hibernate.ddl-auto=update`) while keeping `eureka.client.enabled=${EUREKA_ENABLED:true}`.
  2. Isolated the caller's identity inside **one single class** (`CurrentUser`), which now reads it from the Keycloak token.
  3. Added a single `@RestControllerAdvice` (`GlobalExceptionHandler`) and a consistent JSON error record (`ApiError`) for `400`, `401`, `403`, `404`, and `409` responses.
  4. Configured Swagger UI (`/swagger-ui.html`) with a bearer-token security scheme so endpoints can be tested directly in the browser.
  5. Removed the placeholder `GET /api/v1/complaints` stub from `HelloController` while keeping `GET /hello`.

### Main files
- `src/main/resources/application.properties` — Local runtime configuration (port `8081`, PostgreSQL on `localhost:5433`, `ddl-auto=update`, `open-in-view=false`, RabbitMQ auto-config excluded, Eureka toggle `EUREKA_ENABLED`, Swagger path `/swagger-ui.html`, Actuator `health,info,prometheus`).
- `src/main/resources/application-docker.properties` — Docker runtime configuration (PostgreSQL on `postgres-ms1:5432`, Config Server, Eureka, RabbitMQ).
- `src/main/java/tn/esprit/greencity/citizen/security/SecurityConfig.java` — Requires a valid Keycloak token on everything except `/hello`, health, metrics and the API documentation. Answers `401` as an `ApiError`.
- `src/main/java/tn/esprit/greencity/citizen/security/CurrentUser.java` — Reads the user (`sub`), role and `city_id` from the token. Provides `requireIdentity()`, `requireRole(Role...)`, `requireAdminOf(cityId)`, `requireOwnerOrAdminOf(owner, cityId)` and `requireOwner(owner)`.
- `src/main/java/tn/esprit/greencity/citizen/exception/ApiError.java` — Response record with `timestamp`, `status`, `error`, `message`, `path`, and optional `fieldErrors` (omitted when `null`).
- `src/main/java/tn/esprit/greencity/citizen/exception/BadRequestException.java` — Maps to `400`.
- `src/main/java/tn/esprit/greencity/citizen/exception/UnauthorizedException.java` — Maps to `401`.
- `src/main/java/tn/esprit/greencity/citizen/exception/ForbiddenException.java` — Maps to `403`.
- `src/main/java/tn/esprit/greencity/citizen/exception/ResourceNotFoundException.java` — Maps to `404`.
- `src/main/java/tn/esprit/greencity/citizen/exception/ConflictException.java` — Maps to `409`.
- `src/main/java/tn/esprit/greencity/citizen/exception/GlobalExceptionHandler.java` — Handles Bean Validation errors (`MethodArgumentNotValidException`, `ConstraintViolationException`), malformed JSON, type mismatches, missing request params, domain exceptions, and `DataIntegrityViolationException` (`409`).
- `src/main/java/tn/esprit/greencity/citizen/config/OpenApiConfig.java` — Defines OpenAPI info and registers the Keycloak bearer token scheme globally.
- `src/main/java/tn/esprit/greencity/citizen/controller/HelloController.java` — Keeps only `GET /hello`.

### Endpoints & errors
| Method | Path | Who can call it | Response | Possible errors |
|---|---|---|---|---|
| `GET` | `/hello` | Anyone (no headers needed) | `200 OK` (service status map) | — |

### Tests
- `src/test/java/tn/esprit/greencity/citizen/CitizenComplaintApplicationTests.java` (1 test, Eureka disabled via `@SpringBootTest(properties = "eureka.client.enabled=false")`):
  - `contextLoadsAndHelloResponds`
- `src/test/java/tn/esprit/greencity/citizen/security/CurrentUserTest.java` (10 tests):
  - `returnsIdentityForValidCitizenHeaders`
  - `trimsAndAcceptsCaseInsensitiveAdminRole`
  - `throwsUnauthorizedWhenUserIdMissing`
  - `throwsUnauthorizedWhenUserIdBlank`
  - `throwsUnauthorizedWhenRoleMissing`
  - `throwsForbiddenWhenRoleInvalid`
  - `requireRoleRejectsMismatchWithForbidden`
  - `requireOwnerOrAdminAllowsOwnerAndAdminAndRejectsOtherCitizen`
  - `requireOwnerRejectsAdminWhoIsNotOwner`
  - `throwsUnauthorizedWhenNoRequestContext`
- `src/test/java/tn/esprit/greencity/citizen/exception/GlobalExceptionHandlerTest.java` (7 tests):
  - `handlesValidationErrorsAs400`
  - `handlesMalformedJsonAs400`
  - `handlesTypeMismatchAs400`
  - `handlesUnauthorizedAs401`
  - `handlesForbiddenAs403`
  - `handlesNotFoundAs404`
  - `handlesConflictAs409`
- `src/test/java/tn/esprit/greencity/citizen/config/OpenApiConfigTest.java` (2 tests, updated after Step 4):
  - `openApiExposesTemporaryAuthHeadersAndRealComplaintsEndpoint`
  - `complaintsEndpointRequiresAuthHeaders`

---

## Step 2 — City

### What was built and why
- Municipalities (`City`) are the base reference data used by citizen profiles and complaints.
- Soft delete (`isActive = false`) preserves historical complaints linked to a city.
- Duplicate detection checks `name + postalCode` **case-insensitively** on both `POST` and `PUT` (plus a DB unique constraint `uk_city_name_postal_code`).
- Default `GET /api/v1/cities` returns active cities only; `ADMIN` can pass `?includeInactive=true`.
- Added a local data seeder (`CityDataInitializer`) with `@Profile("!docker & !test")` that inserts 3 sample cities (**Tunis**, **Ariana**, **Sfax**) only when the `cities` table is empty.

### Main files
- `src/main/java/tn/esprit/greencity/citizen/entity/City.java` — Table `cities` with `id`, `name` (max 120), `region` (max 120), `address` (max 255), `postalCode` (column `postal_code`, max 20), `isActive` (column `is_active`, default `true`).
- `src/main/java/tn/esprit/greencity/citizen/repository/CityRepository.java` — `findByIsActiveTrue()`, `existsByNameIgnoreCaseAndPostalCodeIgnoreCase(...)`, `existsByNameIgnoreCaseAndPostalCodeIgnoreCaseAndIdNot(...)`.
- `src/main/java/tn/esprit/greencity/citizen/dto/CityRequest.java` — Validates required trimmed fields and max lengths (`name`, `region`, `address`, `postalCode`).
- `src/main/java/tn/esprit/greencity/citizen/dto/CityResponse.java` — Exposes `id`, `name`, `region`, `address`, `postalCode`, `isActive` with `CityResponse.from(City)`.
- `src/main/java/tn/esprit/greencity/citizen/service/CityService.java` — Enforces role checks, trims text, rejects duplicates with `409`, soft-deletes on `deactivate(id)`.
- `src/main/java/tn/esprit/greencity/citizen/controller/CityController.java` — REST endpoints under `/api/v1/cities` with Swagger annotations.
- `src/main/java/tn/esprit/greencity/citizen/config/CityDataInitializer.java` — Seeds Tunis (`1000`), Ariana (`2080`), and Sfax (`3000`) on local runs when the table is empty (`@Profile("!docker & !test")`).

### Endpoints & errors
| Method | Path | Who can call it | Response | Possible errors |
|---|---|---|---|---|
| `GET` | `/api/v1/cities?includeInactive=false` | `CITIZEN` or `ADMIN` (`includeInactive=true` requires `ADMIN`) | `200 OK` (`List<CityResponse>`) | `401` missing headers, `403` invalid role or non-admin requesting inactive cities |
| `GET` | `/api/v1/cities/{id}` | `CITIZEN` or `ADMIN` | `200 OK` (`CityResponse`) | `401`, `403` invalid role, `404` city not found |
| `POST` | `/api/v1/cities` | `ADMIN` | `201 Created` (`Location` + `CityResponse`) | `400` validation, `401`, `403` non-admin, `409` duplicate `name + postalCode` |
| `PUT` | `/api/v1/cities/{id}` | `ADMIN` of this city | `200 OK` (`CityResponse`) | `400` validation, `401`, `403` non-admin or other city, `404` not found, `409` duplicate with another city |
| `DELETE` | `/api/v1/cities/{id}` | `ADMIN` of this city | `204 No Content` (sets `isActive=false`) | `401`, `403` non-admin or other city, `404` not found |

### Tests
- `src/test/java/tn/esprit/greencity/citizen/controller/CityControllerTest.java` (10 tests, `@ActiveProfiles("test")`):
  - `testProfileDoesNotSeedCities`
  - `missingTokenReturns401`
  - `invalidRoleReturns403`
  - `adminCanCreateCityAndDuplicateCheckIsCaseInsensitive`
  - `createCityValidationErrorsReturn400`
  - `citizenCannotCreateUpdateDeleteOrListInactiveCities`
  - `listFiltersInactiveCitiesAndAdminCanIncludeInactive`
  - `getByIdWorksForAnyRoleAndReturns404WhenMissing`
  - `updateAllowsSameIdentityButRejectsDuplicateWithAnotherCity`
  - `deleteSoftDeactivatesCity`
- `src/test/java/tn/esprit/greencity/citizen/config/CityDataInitializerTest.java` (3 unit tests):
  - `seedsThreeActiveCitiesWhenTableIsEmpty`
  - `doesNotSeedWhenTableIsNotEmpty`
  - `excludesDockerAndTestProfiles`

---

## Step 3 — CitizenProfile

### What was built and why
- Stores only the link between a Keycloak user (`keycloakUserId`, unique) and their home `City` (`@ManyToOne`). No personal identity fields (name, email, phone, password) are stored because Keycloak owns identity.
- A citizen can create or update their home city with `PUT /api/v1/citizens/me`. Selecting an inactive city is rejected with `409`.

### Main files
- `src/main/java/tn/esprit/greencity/citizen/entity/CitizenProfile.java` — Table `citizen_profiles` with `id`, unique `keycloakUserId` (column `keycloak_user_id`, max 100), and `city` (`@ManyToOne`, FK `city_id`, non-null).
- `src/main/java/tn/esprit/greencity/citizen/repository/CitizenProfileRepository.java` — `findByKeycloakUserId(String)`.
- `src/main/java/tn/esprit/greencity/citizen/dto/CitizenProfileRequest.java` — `cityId` (`@NotNull`).
- `src/main/java/tn/esprit/greencity/citizen/dto/CitizenProfileResponse.java` — `id`, `keycloakUserId`, `city` (`CityResponse`).
- `src/main/java/tn/esprit/greencity/citizen/service/CitizenProfileService.java` — Enforces `CITIZEN` role, checks city exists (`404`) and is active (`409`), creates or updates the profile.
- `src/main/java/tn/esprit/greencity/citizen/controller/CitizenProfileController.java` — REST endpoints under `/api/v1/citizens`.

### Endpoints & errors
| Method | Path | Who can call it | Response | Possible errors |
|---|---|---|---|---|
| `GET` | `/api/v1/citizens/me` | `CITIZEN` | `200 OK` (`CitizenProfileResponse`) | `401`, `403` non-citizen, `404` profile not created yet |
| `PUT` | `/api/v1/citizens/me` | `CITIZEN` | `200 OK` (`CitizenProfileResponse`, creates or updates) | `400` null `cityId`, `401`, `403` non-citizen, `404` city not found, `409` selected city is inactive |

### Tests
- `src/test/java/tn/esprit/greencity/citizen/controller/CitizenProfileControllerTest.java` (6 tests, `@ActiveProfiles("test")`):
  - `missingTokenReturns401`
  - `adminCannotAccessCitizenProfileEndpoints`
  - `getProfileReturns404WhenNotCreatedYet`
  - `citizenCanCreateAndUpdateOwnProfile`
  - `putProfileRejectsInactiveCityWith409AndMissingCityWith404`
  - `putProfileRejectsNullCityIdWith400`

---

## Step 4 — Complaint CRUD & Enums

### What was built and why
- Core complaint lifecycle and audit trail:
  - Added the 3 MS1 enums stored as strings (`@Enumerated(EnumType.STRING)`).
  - Citizens submit complaints **without** sending `cityId`; the city is copied from their `CitizenProfile` at creation time (missing profile or inactive home city returns `409`).
  - Moving to a new city later does **not** change existing complaints.
  - New complaints start with status `SUBMITTED` and priority `MEDIUM` if none is given, and automatically write an initial `ComplaintStatusHistory` row (`oldStatus = null`, `newStatus = SUBMITTED`, `changedBy = citizenId`, `comment = "Complaint submitted"`).
  - Paginated listing uses JPA `Specification` so `ADMIN` sees only the complaints of their own city and can filter by `status`, while `CITIZEN` **always** has `citizenKeycloakId = currentUser.userId()` applied, so they can never see another citizen's complaints regardless of query filters.
  - Update and hard delete are allowed **only** by the owner (not even `ADMIN`) and **only** while status is `SUBMITTED` (otherwise `409`). Hard delete cascades to `statusHistory` (and `attachments` once Step 5 was added).

### Main files
- Enums:
  - `src/main/java/tn/esprit/greencity/citizen/entity/ProblemCategory.java` — `ILLEGAL_DUMPING`, `OVERFLOWING_BIN`, `DAMAGED_TREE`, `ROAD_DAMAGE`, `STREET_CLEANING`, `WATER_LEAK`, `OTHER`.
  - `src/main/java/tn/esprit/greencity/citizen/entity/Priority.java` — `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`.
  - `src/main/java/tn/esprit/greencity/citizen/entity/ComplaintStatus.java` — `SUBMITTED`, `UNDER_REVIEW`, `VALIDATED`, `REJECTED`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`.
- Entities:
  - `src/main/java/tn/esprit/greencity/citizen/entity/Complaint.java` — Table `complaints` with `id`, `citizenKeycloakId`, `city` (`@ManyToOne`), `category`, `title` (max 200), `description` (max 2000), `latitude`, `longitude`, `priority` (default `MEDIUM`), `status` (default `SUBMITTED`), `validatedBy`, `createdAt`, `validatedAt`, `statusHistory` (ordered by `changedAt ASC, id ASC`), and helper `addStatusHistory(...)`.
  - `src/main/java/tn/esprit/greencity/citizen/entity/ComplaintStatusHistory.java` — Table `complaint_status_history` with `id`, `complaint` (`@ManyToOne`), `oldStatus` (nullable), `newStatus`, `changedBy`, `comment` (max 500), `changedAt`.
- Repositories:
  - `src/main/java/tn/esprit/greencity/citizen/repository/ComplaintRepository.java` — Extends `JpaRepository` and `JpaSpecificationExecutor`.
  - `src/main/java/tn/esprit/greencity/citizen/repository/ComplaintStatusHistoryRepository.java` — `findByComplaintIdOrderByChangedAtAscIdAsc(Long)`.
- DTOs:
  - `src/main/java/tn/esprit/greencity/citizen/dto/CreateComplaintRequest.java` — `category`, `title`, `description`, `latitude` (`[-90, 90]`), `longitude` (`[-180, 180]`), optional `priority`. No `cityId`, `status`, or owner.
  - `src/main/java/tn/esprit/greencity/citizen/dto/UpdateComplaintRequest.java` — Editable fields only (`category`, `title`, `description`, `latitude`, `longitude`, optional `priority` — keeps existing priority if `null`).
  - `src/main/java/tn/esprit/greencity/citizen/dto/ComplaintResponse.java` — Summary view (`id`, `citizenKeycloakId`, `cityId`, `cityName`, `category`, `title`, `description`, `latitude`, `longitude`, `priority`, `status`, `validatedBy`, `createdAt`, `validatedAt`).
  - `src/main/java/tn/esprit/greencity/citizen/dto/ComplaintDetailResponse.java` — Full view with nested `CityResponse`, `attachments`, and `history`.
  - `src/main/java/tn/esprit/greencity/citizen/dto/ComplaintStatusHistoryResponse.java` — History entry fields.
- Service & controller:
  - `src/main/java/tn/esprit/greencity/citizen/service/ComplaintService.java`
  - `src/main/java/tn/esprit/greencity/citizen/controller/ComplaintController.java` (default pagination: `size = 20`, sort `createdAt DESC`).

### Endpoints & errors
| Method | Path | Who can call it | Response | Possible errors |
|---|---|---|---|---|
| `POST` | `/api/v1/complaints` | `CITIZEN` | `201 Created` (`Location` + `ComplaintResponse`) | `400` validation (incl. lat/lng range), `401`, `403` non-citizen, `409` missing profile or inactive home city |
| `GET` | `/api/v1/complaints?cityId=&status=&page=&size=&sort=` | `CITIZEN` (own only) or `ADMIN` (own city only) | `200 OK` (`Page<ComplaintResponse>`) | `400` invalid filter param, `401`, `403` invalid role |
| `GET` | `/api/v1/complaints/{id}` | Owner or `ADMIN` of the city | `200 OK` (`ComplaintDetailResponse` with city, attachments, history) | `401`, `403` other citizen, `404` not found |
| `PUT` | `/api/v1/complaints/{id}` | Owner only | `200 OK` (`ComplaintResponse`) | `400` validation, `401`, `403` non-owner (incl. `ADMIN`), `404` not found, `409` status is not `SUBMITTED` |
| `DELETE` | `/api/v1/complaints/{id}` | Owner only | `204 No Content` (hard delete + cascades) | `401`, `403` non-owner (incl. `ADMIN`), `404` not found, `409` status is not `SUBMITTED` |

### Tests
- `src/test/java/tn/esprit/greencity/citizen/controller/ComplaintControllerTest.java` (7 tests, `@ActiveProfiles("test")`):
  - `createComplaintCopiesHomeCityDefaultsPriorityAndWritesHistoryRow`
  - `complaintKeepsOriginalCityAfterCitizenMoves`
  - `createComplaintFailsWith409WhenNoProfileOrInactiveCity`
  - `createComplaintRejectsAdminWith403AndInvalidCoordinatesWith400`
  - `citizenNeverSeesAnotherCitizensComplaintEvenWithCityFilterAndAdminCanFilterByCity`
  - `onlyOwnerCanUpdateWhileSubmitted`
  - `onlyOwnerCanHardDeleteWhileSubmittedAndHistoryIsRemoved`

---

## Step 5 — Attachments

### What was built and why
- Stores metadata for complaint photos/documents (no binary file upload in Phase 1).
- Validates that `fileUrl` is a required `http(s)` URL (max 500 characters, valid host and port `<= 65535`) and `fileType` is strictly one of `image/jpeg`, `image/png`, or `application/pdf`.
- Only the complaint owner can add or delete attachments, and only while the complaint is `SUBMITTED` (otherwise `409`). Both the owner and `ADMIN` can list attachments.
- Deleting an attachment checks both `attachmentId` **and** `complaintId` so one complaint's URL cannot delete another complaint's attachment.
- Added `attachments` to `ComplaintDetailResponse` so `GET /api/v1/complaints/{id}` returns both attachments and history.

### Main files
- `src/main/java/tn/esprit/greencity/citizen/entity/ReportAttachment.java` — Table `report_attachments` with `id`, `complaint` (`@ManyToOne`, FK `complaint_id`), `fileUrl` (column `file_url`, max 500), `fileType` (column `file_type`, max 50), `uploadedAt` (column `uploaded_at`).
- `src/main/java/tn/esprit/greencity/citizen/entity/Complaint.java` — Updated with `@OneToMany` `attachments` (`cascade = ALL, orphanRemoval = true`, ordered by `uploadedAt ASC, id ASC`).
- `src/main/java/tn/esprit/greencity/citizen/repository/ReportAttachmentRepository.java` — `findByComplaintIdOrderByUploadedAtAscIdAsc(Long)` and `findByIdAndComplaintId(Long, Long)`.
- `src/main/java/tn/esprit/greencity/citizen/dto/AttachmentRequest.java` — `@NotBlank`, `@Size(max = 500)`, `@Pattern` for `http(s)` URL and allowed MIME types.
- `src/main/java/tn/esprit/greencity/citizen/dto/AttachmentResponse.java` — `id`, `complaintId`, `fileUrl`, `fileType`, `uploadedAt`.
- `src/main/java/tn/esprit/greencity/citizen/dto/ComplaintDetailResponse.java` — Updated to include `List<AttachmentResponse> attachments` alongside `List<ComplaintStatusHistoryResponse> history`.
- `src/main/java/tn/esprit/greencity/citizen/service/AttachmentService.java` — Owner/status checks, `URI` host and port validation, CRUD operations.
- `src/main/java/tn/esprit/greencity/citizen/controller/AttachmentController.java` — REST endpoints under `/api/v1/complaints/{id}/attachments`.

### Endpoints & errors
| Method | Path | Who can call it | Response | Possible errors |
|---|---|---|---|---|
| `POST` | `/api/v1/complaints/{id}/attachments` | Owner only | `201 Created` (`Location` + `AttachmentResponse`) | `400` invalid URL or file type, `401`, `403` non-owner (incl. `ADMIN`), `404` complaint not found, `409` complaint not `SUBMITTED` |
| `GET` | `/api/v1/complaints/{id}/attachments` | Owner or `ADMIN` | `200 OK` (`List<AttachmentResponse>`) | `401`, `403` other citizen, `404` complaint not found |
| `DELETE` | `/api/v1/complaints/{id}/attachments/{attachmentId}` | Owner only | `204 No Content` | `401`, `403` non-owner (incl. `ADMIN`), `404` complaint or attachment not found (or mismatch), `409` complaint not `SUBMITTED` |

### Tests
- `src/test/java/tn/esprit/greencity/citizen/controller/AttachmentControllerTest.java` (6 tests, `@ActiveProfiles("test")`):
  - `missingTokenReturns401`
  - `ownerCanAddListAndSeeAttachmentsAndHistoryInComplaintDetails`
  - `validatesFileUrlAndFileType`
  - `enforcesOwnershipRules`
  - `rejectsChangesWhenComplaintNotSubmittedAndAllowsDeleteWhileSubmitted`
  - `deleteRejectsAttachmentFromDifferentComplaintAndComplaintDeleteCascadesAttachments`

---

## Step 6 — Validate and Reject

### What was built and why
- Lets an `ADMIN` of the complaint's city approve (`validate`) or refuse (`reject`) complaints that are in `SUBMITTED` or `UNDER_REVIEW` status. Any other status returns `409`.
- **Validate:** optional body with `priority` override. Records `validatedBy` (the admin's Keycloak `sub`), `validatedAt`, sets status to `VALIDATED`, appends a history row, and leaves two `// TODO (Phase 3)` markers where RabbitMQ event publishing (`ComplaintValidated`) and the OpenFeign call to MS5 will be added.
- **Reject:** requires a non-blank `reason` (max 500 chars), sets status to `REJECTED`, and stores the trimmed `reason` in the new history row's `comment`.
- Both endpoints return `ComplaintDetailResponse` so callers immediately see the updated complaint, attachments, and history.

### Main files
- `src/main/java/tn/esprit/greencity/citizen/dto/ValidateComplaintRequest.java` — Optional `Priority priority`.
- `src/main/java/tn/esprit/greencity/citizen/dto/RejectComplaintRequest.java` — Required `String reason` (`@NotBlank`, `@Size(max = 500)`).
- `src/main/java/tn/esprit/greencity/citizen/service/ComplaintService.java` — Added `validate(id, request)`, `reject(id, request)`, and `ensureReviewable(complaint)`.
- `src/main/java/tn/esprit/greencity/citizen/controller/ComplaintController.java` — Added `PUT /{id}/validate` (`@RequestBody(required = false)`) and `PUT /{id}/reject`.

### Endpoints & errors
| Method | Path | Who can call it | Response | Possible errors |
|---|---|---|---|---|
| `PUT` | `/api/v1/complaints/{id}/validate` | `ADMIN` of the city | `200 OK` (`ComplaintDetailResponse`) | `400` invalid priority value, `401`, `403` non-admin, `404` not found, `409` status not `SUBMITTED` or `UNDER_REVIEW` |
| `PUT` | `/api/v1/complaints/{id}/reject` | `ADMIN` of the city | `200 OK` (`ComplaintDetailResponse`) | `400` missing/blank/too-long `reason`, `401`, `403` non-admin, `404` not found, `409` status not `SUBMITTED` or `UNDER_REVIEW` |

### Tests
- `src/test/java/tn/esprit/greencity/citizen/controller/ComplaintValidationControllerTest.java` (8 tests, `@ActiveProfiles("test")`):
  - `missingTokenReturns401`
  - `citizenGets403OnValidateAndReject`
  - `adminCanValidateFromSubmittedWithoutBodyKeepingExistingPriority`
  - `adminCanValidateFromUnderReviewAndOverridePriority`
  - `adminCanRejectFromSubmittedOrUnderReviewAndReasonIsStoredInHistory`
  - `rejectRequiresNonBlankReason`
  - `validateAndRejectReturn409ForInvalidStatuses` (checks `VALIDATED`, `REJECTED`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`)
  - `validateAndRejectReturn404WhenComplaintMissing`

---

## Test Summary (Phase 1, After Step 6)

Phase 2 moved these tests to Keycloak tokens and added the city limit.

Total: **60 tests, 0 failures, 0 errors, 0 skipped**

| Test class | Tests |
|---|---|
| `CitizenComplaintApplicationTests` | 1 |
| `CityDataInitializerTest` | 3 |
| `OpenApiConfigTest` | 2 |
| `AttachmentControllerTest` | 6 |
| `CitizenProfileControllerTest` | 6 |
| `CityControllerTest` | 10 |
| `ComplaintControllerTest` | 7 |
| `ComplaintValidationControllerTest` | 8 |
| `GlobalExceptionHandlerTest` | 7 |
| `CurrentUserTest` | 10 |

> **Important:** Because `application.properties` was updated after Step 6 to point to PostgreSQL at `localhost:5433`, running `mvn test` now requires either PostgreSQL running on `localhost:5433` **or** passing H2 datasource overrides on the command line (or adding a `src/test/resources/application-test.properties`).

---

## How to Run the Project

From `Backend/microservices/ms1-citizen-complaint`:

### Option A — With PostgreSQL on `localhost:5433` (matches current `application.properties`)
Make sure the PostgreSQL container for MS1 is running and exposing `localhost:5433` (`greencity_citizen_db`, user `greencity`, password `greencity`), then:
```powershell
$env:EUREKA_ENABLED="false"
mvn spring-boot:run
```

### Option B — Standalone with in-memory H2 (no Docker needed)
```powershell
$env:EUREKA_ENABLED="false"
mvn spring-boot:run "-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:h2:mem:greencity_citizen_db;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE --spring.datasource.driver-class-name=org.h2.Driver --spring.datasource.username=sa --spring.datasource.password="
```

Except in tests, `CityDataInitializer` automatically seeds 3 cities if the `cities` table is empty: **Tunis** (`1000`), **Ariana** (`2080`), **Sfax** (`3000`).

### Run tests
```powershell
# With PostgreSQL running on localhost:5433
mvn test

# Or overriding datasource to H2 in-memory
mvn test "-Dspring.datasource.url=jdbc:h2:mem:greencity_citizen_db;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE" "-Dspring.datasource.driver-class-name=org.h2.Driver" "-Dspring.datasource.username=sa" "-Dspring.datasource.password="
```

---

## How to Try It

### Swagger UI
1. Open `http://localhost:8081/swagger-ui.html`.
2. Click **Authorize** and paste an access token ([how to get one](../../../../Documentation/keycloak/README.md#get-a-token-for-swagger-postman-or-curl)).
3. Try endpoints under **Cities**, **Citizen Profile**, **Complaints**, and **Attachments**.

### Quick end-to-end flow (`curl.exe` in PowerShell)
```powershell
# 0. Sign in as the citizen and as the administrator of Tunis (tokens last 5 minutes)
$url = "http://localhost:8180/realms/greencity/protocol/openid-connect/token"
$citizen = (Invoke-RestMethod -Method Post $url -Body @{ grant_type='password'; client_id='greencity-frontend'; username='citizen1'; password='citizen123' }).access_token
$admin = (Invoke-RestMethod -Method Post $url -Body @{ grant_type='password'; client_id='greencity-frontend'; username='admin1'; password='admin123' }).access_token

# 1. Check health / hello (no token needed)
curl.exe http://localhost:8081/hello

# 2. List seeded cities
curl.exe -H "Authorization: Bearer $citizen" http://localhost:8081/api/v1/cities

# 3. Set citizen home city (city id 1 = Tunis)
curl.exe -X PUT http://localhost:8081/api/v1/citizens/me `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $citizen" `
  -d '{\"cityId\":1}'

# 4. Submit a complaint (priority defaults to MEDIUM, status SUBMITTED)
curl.exe -X POST http://localhost:8081/api/v1/complaints `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $citizen" `
  -d '{\"category\":\"OVERFLOWING_BIN\",\"title\":\"Bin full\",\"description\":\"Needs emptying\",\"latitude\":36.8065,\"longitude\":10.1815}'

# 5. Add attachment metadata (owner only, while SUBMITTED)
curl.exe -X POST http://localhost:8081/api/v1/complaints/1/attachments `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $citizen" `
  -d '{\"fileUrl\":\"https://cdn.example.com/photos/bin.jpg\",\"fileType\":\"image/jpeg\"}'

# 6. View full complaint details (city, attachments, history)
curl.exe -H "Authorization: Bearer $citizen" http://localhost:8081/api/v1/complaints/1

# 7. Validate complaint as ADMIN (optional priority override)
curl.exe -X PUT http://localhost:8081/api/v1/complaints/1/validate `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer $admin" `
  -d '{\"priority\":\"HIGH\"}'

# 8. Filter the complaints of the ADMIN's city by status
curl.exe -H "Authorization: Bearer $admin" "http://localhost:8081/api/v1/complaints?status=VALIDATED&page=0&size=10"
```

---

## What Is Left for Later Phases

### Phase 3 — Inter-service Communication
1. **Publish `ComplaintValidated` (MS1 → RabbitMQ → MS3):**
   - Configure RabbitMQ topic exchange `greencity.events`, JSON message converter, event payload DTO (with `eventId`), and publisher.
   - Replace the `// TODO (Phase 3)` in `ComplaintService.validate(...)` so validating a complaint publishes `ComplaintValidated`.
2. **Consume `TaskAssigned` and `TaskCompleted` (MS3 → RabbitMQ → MS1):**
   - Declare durable queues and DLX/DLQ bindings.
   - Add idempotent listeners (deduplicating on `eventId`) to update complaint status (`ASSIGNED`, `RESOLVED`) and write `ComplaintStatusHistory` rows.
3. **Synchronous call to MS5 (OpenFeign + Resilience4j):**
   - Add the Feign client in `tn.esprit.greencity.citizen.client` (currently contains only `.gitkeep`) to request Top-3 employee recommendations from MS5 during validation.
   - Wrap it with Resilience4j circuit breaker / timeout fallback so complaint validation still succeeds when MS5 is unavailable.
   - Replace the second `// TODO (Phase 3)` in `ComplaintService.validate(...)`.
4. **Integration & profile verification:**
   - Add a `src/test/resources/application-test.properties` (if desired) so `mvn test` always uses H2 even while `application.properties` targets local PostgreSQL on port `5433`.
   - Test MS1 end-to-end with the Docker stack (PostgreSQL, Eureka, Config Server, RabbitMQ, MS3, MS5).
