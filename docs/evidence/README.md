# Final submission evidence

This folder is the evidence index for the PayLink final report.

## Captured evidence (2026-12-19)

| Evidence | What it demonstrates | Status |
|---|---|---|
| Swagger UI | OpenAPI documentation is served at `localhost:8081/swagger-ui/index.html`; API groups/endpoints are visible. | Captured in conversation; include in final PDF appendix. |
| Actuator health | `/actuator/health` returns `{"status":"UP"}`. | Captured in conversation; include in final PDF appendix. |
| Docker Compose | `paylink-app`, PostgreSQL and RabbitMQ report healthy; AquaCo, ElectroCo and TopUpNet mocks are running. | Captured in conversation; include in final PDF appendix. |
| NFR-02 load test | 6,000/6,000 COMPLETED, 100.0 payments/s, 60.01 seconds, zero errors; p50 85 ms, p95 4,165 ms, p99 4,899 ms. | Captured in conversation; include in final PDF appendix. |

## Still required before calling the package complete

- Capture the final local `./mvnw.cmd clean verify` output and JaCoCo HTML summary from the exact final revision.
- Add the final demo recording/link if required by the course brief.
- Export the report as PDF after the remaining evidence is inserted.

The screenshot captures are not embedded in this Markdown file because they were supplied as chat attachments rather than repository files. They must be copied into this folder (or included in the generated PDF appendix) from the original image files before the branch is merged.
