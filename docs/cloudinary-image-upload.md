# Lost Report Image Upload

`POST /api/v1/lost-reports` accepts `multipart/form-data` and requires a JWT bearer token.
The legacy JSON-only request format is no longer supported. An authenticated JSON-only POST
receives HTTP 415; send the report as a multipart request instead.

## Multipart API Contract

- Exactly one `report` part is required. Its media type must have the `application/json`
  type and subtype; valid parameters such as `charset=UTF-8` are accepted.
- At most one optional `photo` part is allowed. A duplicate `report` or duplicate `photo`
  is rejected with HTTP 400 and `INVALID_REQUEST`.
- The controller validates the counts of `report` and `photo`, but does not explicitly
  reject additional multipart parts with other names.
- The report JSON accepts only the documented report properties. Unknown properties and
  the reserved `photoUrl`, `photo_url`, `publicId`, and `public_id` properties are rejected
  with HTTP 400 and `INVALID_REQUEST`.
- With a photo, the response's `photoUrl` contains the validated HTTPS Cloudinary delivery
  URL. Without a photo, the internal response value is null and the current JSON response
  omits `photoUrl`.
- The internal Cloudinary public identifier is persisted for image lifecycle operations but
  is not included in the API response. Clients must not send it in the report JSON.

## Image Validation

The optional photo must be one of these matching filename-extension and MIME-type pairs:

| Format | MIME type | Filename extension |
| --- | --- | --- |
| JPEG | `image/jpeg` | `.jpg` or `.jpeg` |
| PNG | `image/png` | `.png` |
| WebP | `image/webp` | `.webp` |

The file limit is exactly 5 MiB (`5 * 1024 * 1024` bytes). The servlet multipart request
limit is 6 MiB. Image dimensions may be at most 8192 pixels in either direction and at most
25,000,000 pixels in total.

Validation checks that the filename extension matches the declared MIME type and decoded
format; checks the format's file signature and container integrity (including PNG chunk
CRCs and WebP RIFF length); reads dimensions; and fully decodes the image. Invalid or
corrupt image content is rejected before Cloudinary is called.

## Database Persistence

Flyway V4 (`V4__add_photo_public_id_to_post.sql`) adds nullable `post.photo_public_id`
(`VARCHAR(255)`) and the partial unique index `uq_post_photo_public_id`, which indexes only
non-null identifiers. Existing `post.photo` values are preserved; existing external photo
URLs remain compatible and their new `photo_public_id` values are null.

## Transaction Management and Compensation

Cloudinary upload occurs before the database transaction. Location and post persistence
then run together in the transactional persistence service. If that transaction is
confirmed rolled back after an image upload, the service attempts to delete the image.

For an upload with an uncertain result, the service performs delayed `find` checks. A
confirmed existing image is reused; after confirmed absence, cleanup is attempted and
follow-up checks look for a late upload. If lookup cannot confirm the result, the image is
preserved rather than deleted speculatively.

If the database transaction outcome is uncertain, the service checks whether the report
and its photo identifier were persisted. It returns the result when persistence is
confirmed. If commit or rollback cannot be confirmed, it preserves the image and returns
the uncertain-creation error rather than risking deletion of an image referenced by a
committed report.

## Local Cloudinary Configuration

1. Copy `.env.example` to the ignored local `.env` file.
2. Set `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and `CLOUDINARY_API_SECRET` using
   credentials from the Cloudinary dashboard.
3. Optionally adjust the Cloudinary timeout variables.
4. Export the variables before starting Spring Boot:

```bash
set -a && source .env && set +a
bash ./mvnw spring-boot:run
```

The Cloudinary secret is used only by the backend. Do not add it to frontend configuration,
commit it, or include it in logs.

## HTTP Error Responses

| HTTP status | Error code | Meaning |
| --- | --- | --- |
| 201 | — | Lost report created; `photoUrl` is present when an image was uploaded. |
| 401 | `AUTHENTICATION_FAILED` | Missing, invalid, or expired bearer authentication. |
| 400 | `INVALID_REQUEST` | Invalid report JSON/fields, missing or duplicate required parts, duplicate photo parts, or malformed multipart request. |
| 400 | `INVALID_IMAGE` | Mismatched extension/MIME/decoded format, corrupt container data, failed decoding, or invalid dimensions. |
| 413 | `IMAGE_TOO_LARGE` | The image exceeds 5 MiB or the multipart request exceeds the configured request limit. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The request is not multipart, the report part is not supported JSON media type, or the photo MIME type is unsupported. |
| 503 | `IMAGE_STORAGE_UNAVAILABLE` | Cloudinary storage is unavailable or the image operation cannot be safely completed. |
| 503 | `REPORT_CREATION_UNCERTAIN` | The database transaction outcome could not be confirmed after verification. |

Validation errors return HTTP 400 with `INVALID_REQUEST` and may include field-level
validation details. The other error responses use generic public messages and an empty
`fieldErrors` list.

## Cloudinary Timeouts

All Cloudinary timeout environment values are milliseconds. The backend rounds positive
values upward to whole seconds when adapting them to the SDK.

`CLOUDINARY_UPLOAD_DELETE_TIMEOUT_MS` defaults to `10000` ms. Cloudinary HTTP5 2.6.0's
`UploaderStrategy` builds one global `Configuration.timeout`; it applies that value to
connection-request, connect, and response timeouts. Therefore upload and delete each use
10 seconds for all three timeout types. The SDK's `UploaderStrategy` does not apply the
separate per-request timeout options, so those options are not sent for upload or delete.

`find` uses the Admin API's `ApiStrategy`, which applies per-request timeout options. Its
defaults remain `CLOUDINARY_CONNECTION_REQUEST_TIMEOUT_MS=2000`,
`CLOUDINARY_CONNECT_TIMEOUT_MS=3000`, and `CLOUDINARY_READ_TIMEOUT_MS=10000`; the global
10-second default is overridden for that request with 2, 3, and 10 seconds, respectively.

These are phase-specific HTTP timeouts, not an end-to-end deadline for the report request.
Uncertain-upload lookup retries and compensating delete/find calls can add to the total
response time.

## Testing Strategy

- Unit tests cover image validation, value objects, the Cloudinary client contract,
  upload recovery, compensation, and safe failure diagnostics.
- PostgreSQL integration tests use Testcontainers to exercise migrations, persistence,
  transaction commit/rollback, and image compensation with Cloudinary mocked where needed.
- `LostReportMultipartHttpIntegrationTest` sends a multipart request over a real socket to
  the embedded HTTP server and checks the 413 JSON response.
- `CloudinaryHttp5IntegrationTest` uses the real Cloudinary Java SDK against a local JDK
  HTTP server with fictitious credentials and simulated provider responses. It checks the
  multipart request, uploaded bytes, response parsing, and effective strategy timeouts.
- Automated tests do not make external Cloudinary requests.

Run focused tests, the local SDK integration test, or the complete suite with:

```bash
bash ./mvnw -Dtest=ImageValidatorTest,ValidatedImageTest,ImageUploadServiceTest,\
CloudinaryImageClientTest,CloudinaryPropertiesTest,CloudinaryConfigurationTest test
bash ./mvnw -Dtest=CloudinaryHttp5IntegrationTest test
bash ./mvnw test
```

## cURL Example

```bash
curl --request POST 'http://localhost:8081/api/v1/lost-reports' \
  --header 'Authorization: Bearer <access-token>' \
  --form 'report={
    "title":"Lost dog in Eixample",
    "description":"Brown dog wearing a blue collar",
    "animalType":"DOG",
    "lostAt":"2026-11-20T17:30:00Z",
    "latitude":41.387400,
    "longitude":2.168600,
    "searchRadiusKm":5.00
  };type=application/json' \
  --form 'photo=@./animal.jpg;type=image/jpeg'
```

The photo part can be omitted. Do not include `photoUrl`, `photo_url`, `publicId`, or
`public_id` in the report JSON. Swagger UI at `http://localhost:8081/swagger-ui/index.html`
also exposes the multipart fields and supports bearer-token authorization.

## Known Limitations

Image bytes are uploaded without stripping EXIF metadata; images may retain location,
timestamp, or camera metadata. EXIF removal is not implemented in this release.

Compensation is synchronous and best-effort. An image can remain orphaned if the process
stops between Cloudinary upload and database persistence/compensation, if the transaction
outcome cannot be confirmed (the image is deliberately preserved), or if Cloudinary
deletion fails. There is no scheduled orphan-image reconciliation or transactional outbox
mechanism in this release.

## Backend Module Structure

The image feature follows layered, package-by-feature organization:

```text
image/
├── config/                Cloudinary SDK configuration and bound properties
├── client/                CloudinaryImageClient, the only class calling the SDK
├── exception/             Image validation and storage failures
├── model/                 StoredImage
│   └── valueobject/       ImageSize, ImageDimensions, ImageFormat, ImagePublicId
└── service/               ImageUploadService, ImageValidator, ValidatedImage
```

`ImageUploadService` validates input, coordinates the Cloudinary client, and handles
compensation and uncertain upload outcomes. `ImageValidator` performs file-signature,
container-structure, CRC, ImageIO, dimension-read, and full-decode checks. The immutable
`ValidatedImage` combines the validated image bytes with its format, size, and dimensions.
Its package-private constructor is accessible to code in `image.service`, not exclusively
to `ImageValidator`.

The Value Objects hold the format and numeric invariants independently of Spring, ImageIO,
and the Cloudinary SDK. `ImagePublicId.forLostReport` produces the stable identifier
`rastro/lost-reports/{UUID}`; the Value Object itself accepts valid generic image identifiers.
`LostReportService` depends on `ImageUploadService` and does not depend on the Cloudinary
client or SDK.
