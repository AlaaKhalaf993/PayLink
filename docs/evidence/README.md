# Final submission evidence

The final report and PDF evidence appendix were assembled on 2026-12-19.

## Captured screenshots included in the PDF appendix

| Evidence | What it demonstrates |
|---|---|
| Swagger UI | PayLink API documentation and endpoint groups at localhost:8081. |
| Actuator health | `/actuator/health` returns `{"status":"UP"}`. |
| Docker Compose | Application, PostgreSQL and RabbitMQ are healthy; AquaCo, ElectroCo and TopUpNet mock services are running. |
| NFR-02 | 6,000/6,000 COMPLETED, 100.0 payments/s, 60.01 seconds, 0 errors; p50 85 ms, p95 4,165 ms, p99 4,899 ms. |

The screenshot captures were supplied as conversation attachments and are embedded in the generated PDF appendix. The original image files have not been committed individually to this folder.

## Still required before final sign-off

- Capture the final local `./mvnw.cmd clean verify` output and JaCoCo HTML summary from the exact submission revision, or attach the corresponding successful CI artifacts.
- Add the final demo recording/link if required by the course brief.
- Review and merge the final documentation PR after the existing NFR-02 performance-documentation PR is resolved.
