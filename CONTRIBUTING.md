# Contributing

Contributions are welcome. Please read this before opening a PR.

## Setting up the development environment

Requirements: Java 21, Maven 3.9+, Docker Desktop.

```bash
git clone https://github.com/SculptingSystems/hotel-distribution-platform.git
cd hotel-distribution-platform
docker compose up -d db
mvn spring-boot:run
```

Tests require the database to be running:

```bash
mvn test
```

## Branching

Work on a feature branch, never directly on `main`:

```bash
git checkout -b feat/your-feature-name
# make changes
git push origin feat/your-feature-name
# open a pull request
```

Branch naming: `feat/`, `fix/`, `refactor/`, `docs/` prefixes.

## Commit messages

Keep them short and in the imperative: `add rate plan validation`, `fix N+1 on booking list`, `update README`.

## Code conventions

- Constructor injection only — no `@Autowired` on fields
- DTOs at the API boundary — never expose JPA entities in responses
- Business logic in services, not controllers or entities
- New database columns always via a new Flyway migration — never edit an existing one
- Every new endpoint needs at least one integration test

## Pull requests

Fill in the PR template. CI must pass before merge. One approving review required.

## Reporting bugs

Use the [bug report template](.github/ISSUE_TEMPLATE/bug_report.yml). For security vulnerabilities, see [SECURITY.md](SECURITY.md).
