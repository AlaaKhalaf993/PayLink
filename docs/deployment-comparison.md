# Deployment comparison

PayLink today runs locally with docker compose: the app, PostgreSQL and the
three biller mocks. This page compares it with two cloud options. Costs are
described in relative terms only; check the providers' price pages before a
real decision.

| | Local (docker compose) | Cloud VM | Managed container service |
|---|---|---|---|
| What it is | Compose on a team laptop or self-hosted runner | One rented server running the same compose file | The provider runs our Docker image; database is a managed service |
| Cost | No rent, but a machine that must stay on and someone's time | Small fixed monthly cost, paid even when idle | Pay for what runs; usually the highest cost for a small steady load, plus a managed database fee |
| Scaling | None. One machine, one instance of the app | Vertical only (bigger server) or manual copies behind a load balancer | Horizontal and automatic: more instances when load grows |
| Setup effort | Lowest. Already working | Medium. Install Docker, secure the server, manage updates | Medium to high. Registry, networking, secrets, managed database |
| Main risks | Laptop off or lost means PayLink is down; no backups unless we add them; not reachable by real billers | Single point of failure; we patch the OS and secure it ourselves; manual backups | Cost can grow without notice; provider lock-in; more moving parts to configure |
| Rollback | Check out the previous commit (or `git revert`), run `docker compose up -d --build`, then check `/actuator/health` by hand. The pipeline does not keep tagged images, so there is no image to redeploy | Same, by hand over SSH | Built in: route traffic back to the previous revision |
| Fit for PayLink | Course work, demos, development | A small pilot with real billers | Production with real money and growth |
## Points that matter for a payment system

- **Billers need a public address.** The TopUpNet callback (`/callbacks/topupnet`) must be reachable from outside. A laptop is not; both cloud options solve this.
- **Money data needs backups.** Local has none by default. A managed database gives automated backups and point-in-time recovery; on a VM we must set them up.
- **Secrets.** `ELECTROCO_SECRET` and database passwords must come from environment variables or a secret store, never from the repository. The default `dev-secret` is for mocks only.
- **Database migrations.** Flyway runs at startup. With several app instances (managed containers), migrations must run once, not in every instance.
- **Rollback of a migration.** Rolling back the image does not undo a migration. Migrations must stay backward compatible for one version, or we restore from a backup.
- **Biller timeouts.** The 10 second timeout and the UNKNOWN outcome do not change between environments, but network latency to real billers does; test it before going live.

## Recommendation

Keep docker compose for development and for the course deliverable. For a
first real deployment, use a managed container service with a managed
database, because backups, rollback and a public address matter more for a
payment system than saving a small monthly cost. A VM is a reasonable cheaper
step if the team can maintain the server.