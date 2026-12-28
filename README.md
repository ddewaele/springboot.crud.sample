[![build](https://github.com/ddewaele/springboot.crud.sample/actions/workflows/build.yml/badge.svg)](https://github.com/ddewaele/springboot.crud.sample/actions/workflows/build.yml)

## Introduction

A very simple Spring boot application running on port 8080 exposing a Spring Data REST interface for employee entities. Used for demo purposes.

```
curl http://localhost:8080/employees
curl -X POST -H "Content-Type:application/json" -d '{ "firstName" : "Karl", "lastName" : "Penzhorn" }' http://localhost:8080/employees
curl http://localhost:8080/employees/1
curl -X PUT -H "Content-Type:application/json" -d '{ "firstName" : "Karl", "lastName" : "Smith" }' http://localhost:8080/employees/1
curl http://localhost:8080/employees/1
curl -X DELETE -H "Content-Type:application/json" http://localhost:8080/employees/1
```

## Building
The sample is built using the maven wrapper and needs JDK 25 or newer.
```
./mvnw clean install
```

## Publishing to Maven Central

The artifact is published as `com.github.ddewaele:springboot.crud.sample` through the [Sonatype Central Portal](https://central.sonatype.com) (the old OSSRH service was shut down in 2025). The build uses the `central-publishing-maven-plugin`, which takes the place of the normal deploy step.

### One-time setup

1. Log in to https://central.sonatype.com and check that the `com.github.ddewaele` namespace is listed under *Namespaces*. Namespaces that were registered through OSSRH were migrated to the portal.
2. Generate a user token in the portal (*Account* > *Generate User Token*) and add it to `~/.m2/settings.xml`:
   ```xml
   <settings>
     <servers>
       <server>
         <id>central</id>
         <username>TOKEN_USERNAME</username>
         <password>TOKEN_PASSWORD</password>
       </server>
     </servers>
   </settings>
   ```
3. Maven Central only accepts signed artifacts, so you need a GPG key whose public key is on a key server:
   ```
   gpg --full-generate-key
   gpg --list-secret-keys --keyid-format long
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   ```
4. On macOS, install a passphrase dialog for GPG, otherwise GPG has no way to ask for the passphrase of the key:
   ```
   brew install pinentry-mac
   echo "pinentry-program /opt/homebrew/bin/pinentry-mac" >> ~/.gnupg/gpg-agent.conf
   gpgconf --kill gpg-agent
   ```
5. The release pushes commits and a tag to GitHub, using the URL in the `<scm>` section of `pom.xml` (HTTPS). Make sure git can push to the repository with the account that owns it, for example with `gh auth login` followed by `gh auth setup-git`.

### Releasing from the command line

Run the release from an up to date `master` with no uncommitted changes:

```
echo test | gpg --clearsign > /dev/null
./mvnw -B release:prepare
./mvnw -B release:perform
```

The first command unlocks the GPG key: it asks for the passphrase and the GPG agent then keeps the key unlocked for 10 minutes. This step is required. The release runs its build in batch mode, and in batch mode the signing plugin does not let GPG prompt, so with a locked key the release fails with `gpg: signing failed: No pinentry`. If that happens, unlock the key and run `./mvnw -B release:perform` again; it continues with the tag that was already created.

`-B` (batch mode) accepts the default versions without prompting: the current version without `-SNAPSHOT` as the release version, and the next patch version as the new snapshot. To choose them yourself add `-DreleaseVersion=1.0.0 -DdevelopmentVersion=1.1.0-SNAPSHOT`.

`release:prepare` sets the release version, commits, creates the tag `springboot.crud.sample-<version>`, moves to the next snapshot version and pushes all of that to GitHub. `release:perform` checks out the tag, builds it with the `release` profile (which signs the artifacts) and uploads the bundle to the Central Portal.

The upload is validated and then waits in the portal under *Deployments* until you click *Publish*. Set `autoPublish` to `true` in the plugin configuration in `pom.xml` to skip that manual step.

![A validated deployment in the Central Portal, waiting to be published](docs/images/maven-central-deployment.png)

A published version cannot be changed or removed. Use *Drop* instead of *Publish* if something is wrong with the deployment.

To check the release build without signing or uploading anything:
```
./mvnw clean deploy -Prelease -Dgpg.skip=true -DskipPublishing=true
```

Snapshots can be published with `./mvnw deploy`, after enabling snapshots for the namespace in the portal.

If a release has to be abandoned before anything was pushed, `./mvnw release:clean` removes the `release.properties` and `pom.xml.releaseBackup` files that the release plugin leaves behind.

### Releasing from GitHub

The `release` workflow (`.github/workflows/release.yml`) turns every push to `master`, so every merged pull request, into a release:

1. `release:prepare` sets the release version, tags it and moves `master` to the next snapshot version.
2. `release:perform` builds the tag, signs it and uploads it to Maven Central. It is published immediately (`autoPublish`), without the manual *Publish* click, and a published version cannot be removed.
3. The multi-arch image of the tagged version is pushed to Docker Hub.

A pipeline has no keychain, no GPG agent with an unlocked key and nobody to type a passphrase, so the credentials are handed to the build as repository secrets:

| Secret | Content |
| --- | --- |
| `MAVEN_CENTRAL_USERNAME` | user name of the Central Portal user token |
| `MAVEN_CENTRAL_PASSWORD` | password of the Central Portal user token |
| `GPG_PRIVATE_KEY` | the private signing key |
| `GPG_PASSPHRASE` | the passphrase of that key |
| `DOCKERHUB_USERNAME` | the Docker Hub user name |
| `DOCKERHUB_TOKEN` | a Docker Hub access token with read and write permission |

Setting them from the command line:
```
gpg --list-secret-keys --keyid-format long          # the key id is the part after "sec rsa3072/"
gpg --armor --export-secret-keys <KEY_ID> | gh secret set GPG_PRIVATE_KEY
gh secret set GPG_PASSPHRASE
gh secret set MAVEN_CENTRAL_USERNAME
gh secret set MAVEN_CENTRAL_PASSWORD
```
The last three commands prompt for the value. The Central user name and password are the ones in the `central` server entry of `~/.m2/settings.xml`.

How the workflow uses them: `actions/setup-java` imports the GPG key and generates a `settings.xml` with a `central` server entry that refers to the `MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD` environment variables. The signing plugin reads the passphrase from the `MAVEN_GPG_PASSPHRASE` environment variable, so GPG never needs to prompt.

The two commits and the tag that the workflow pushes do not start another run, because pushes made with the workflow's own token never trigger workflows. For the same reason the `docker-publish` workflow does not run for these tags; the image is pushed by the `release` workflow itself. A release made by hand with `./mvnw release:prepare` is skipped by the `release` workflow, based on its `[maven-release-plugin]` commit message.

## Docker
The image is called `springboot.crud.sample` and is available on [Docker HUB](https://hub.docker.com/r/ddewaele/springboot.crud.sample/). It is a multi-arch image (`linux/arm64` and `linux/amd64`), so the same tag runs on Apple Silicon and on Intel/AMD machines.

Images are built with [Jib](https://github.com/GoogleContainerTools/jib), so no Dockerfile is needed. The image is not built as part of the normal maven build; run one of these explicitly:

```
# image for the architecture of this machine, loaded into the local docker daemon
./mvnw package jib:dockerBuild

# multi-arch image (arm64 + amd64), pushed to the registry (requires docker login)
./mvnw package jib:build
```

The multi-arch build is pushed straight to the registry and does not need a docker daemon. Use `-Djib.to.image=<registry>/<name>` to push somewhere else.

### Pushing to Docker Hub from the command line

Log in once with `docker login` (use a Docker Hub access token as the password), then:
```
./mvnw package jib:build
```
This pushes `ddewaele/springboot.crud.sample:<project version>` and `:latest`. Jib picks up the credentials from the docker login. Without a docker login you can pass them directly:
```
./mvnw package jib:build -Djib.to.auth.username=<user> -Djib.to.auth.password=<access token>
```
To push the image for a released version, check out its tag first (`git checkout springboot.crud.sample-<version>`).

### Pushing to Docker Hub from GitHub

Releases made by the `release` workflow push the image as part of that workflow (see "Releasing from GitHub").

The `docker-publish` workflow (`.github/workflows/docker-publish.yml`) covers the other cases. It runs for every `springboot.crud.sample-*` tag pushed from a developer machine, so a `./mvnw release:prepare` on the command line triggers it, and it can be started by hand from the *Actions* tab.

![GitHub Actions runs after a release: the build of both release commits and the docker-publish run for the tag](docs/images/github-actions-runs.png)

After the run the new version and `latest` are on Docker Hub:

![Tags on Docker Hub after the release](docs/images/docker-hub-tags.png)

It needs two repository secrets (*Settings* > *Secrets and variables* > *Actions*):

- `DOCKERHUB_USERNAME`: the Docker Hub user name
- `DOCKERHUB_TOKEN`: a Docker Hub access token with read and write permission (Docker Hub > *Account settings* > *Personal access tokens*)

or from the command line:
```
gh secret set DOCKERHUB_USERNAME
gh secret set DOCKERHUB_TOKEN
```

The docker image can be started using

```
docker run --name springboot.crud.sample -t \
-p 8080:8080 \
-v /tmp/logs:/var/log \
ddewaele/springboot.crud.sample
```

## Environment variables

You can override the DB connection using the following env vars.

```
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/employee_db
SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/employee_db
SPRING_DATASOURCE_USERNAME=employee_db_user
SPRING_DATASOURCE_PASSWORD=employee_db_user
```

You can also provide environment properties. For example if you want to run against a postgres DB, a specific profile is available:
```
docker run --name springboot.crud.sample -t \
-p 8080:8080 \
-v /tmp/logs:/var/log \
-e "SPRING_PROFILES_ACTIVE=postgres" \
ddewaele/springboot.crud.sample
```

To run the application together with a postgres database, build the image locally and use the compose file:
```
./mvnw package jib:dockerBuild
docker compose up
```

With the `postgres` and `iam` profiles the tables live in a schema called `crud`, which the application creates on startup, and not in `public`. From PostgreSQL 15 on, only the owner of a database may create objects in `public`, so a database user that was merely granted privileges on the database could not create the tables there. Creating a schema of its own only needs the `CREATE` privilege on the database.

## IAM database authentication (AWS)

The `iam` profile connects to Postgres on RDS or Aurora with an IAM token instead of a password. It uses the [AWS Advanced JDBC Wrapper](https://github.com/aws/aws-advanced-jdbc-wrapper) (`software.amazon.jdbc.Driver`), which is part of the image, and takes the AWS credentials from the environment it runs in, for example the ECS task role.

```
SPRING_PROFILES_ACTIVE=iam
SPRING_DATASOURCE_URL=jdbc:aws-wrapper:postgresql://<rds endpoint>:5432/employee_db
SPRING_DATASOURCE_USERNAME=<database user>
```

The role needs `rds-db:connect` for the database user, and the database user needs the `rds_iam` role. The region is read from the RDS endpoint; when the URL uses another host name (a custom DNS name, a proxy), add `?iamRegion=<region>&iamHost=<rds endpoint>` to the URL.

## H2
By default the application uses an H2 database. The h2 console is enabled at http://localhost:8080/h2-console.

## Swagger

Swagger docs are available at http://localhost:8080/v3/api-docs (UI at http://localhost:8080/swagger-ui.html)

## Postgres

### Login to postgres
```
export PATH=$PATH:/Library/PostgreSQL/9.4/bin
psql -U postgres -h localhost
```
### Create the auth server DB
```
CREATE USER employee_db_user WITH PASSWORD 'employee_db_user';
CREATE DATABASE employee_db OWNER employee_db_user;
```
### Verify that you can login
```
psql -h localhost -U employee_db_user -d employee_db
```

### If you want to drop and re-create
```
Ensure you kill all ongoing sessions
SELECT pg_terminate_backend(pg_stat_activity.pid)
FROM pg_stat_activity
WHERE pg_stat_activity.datname = 'employee_db'
  AND pid <> pg_backend_pid();
```
And drop the DB

```
drop database employee_db;
```
## Data
[Mockaroo](https://www.mockaroo.com) is a great service for generating random data.
Go to the site, login with Google+ and you'll be able to download the data using curl
```
curl "https://www.mockaroo.com/2bdc4db0/download?count=1000&key=xxxxx" > "employees.csv"
```

A sample dump is located in the `data` folder of this project.

You can convert that CSV data using awk (see the parse.sh script in the data folder of this project) to either generate import statemenets or curl commands like this:
```
echo $txt | awk -F "," '{printf("INSERT INTO EMPLOYEE(FIRST_NAME,LAST_NAME,EMAIL) VALUES('\''%s'\'','\''%s'\'','\''%s'\'');\n"),$2,$3,$4}'
echo $txt | awk -F "," '{printf("curl -X POST -H \"Content-Type: application/json\" -d '\''{ \"firstName\" : \"%s\", \"lastName\" : \"%s\", \"email\" : \"%s\" }'\'' http://localhost:8080/employees\n"),$2,$3,$4}'
```

See the `parse.sh`


## Testing

The application exposes the employees as a REST resource (Spring Data REST). The examples below use `curl` against a local instance on port 8080.

```
# is the application up
curl http://localhost:8080/actuator/health

# list the employees
curl http://localhost:8080/employees

# create one
curl -X POST http://localhost:8080/employees \
  -H 'Content-Type: application/json' \
  -d '{"firstName":"Ada","lastName":"Lovelace","email":"ada@example.com"}'

# fetch, update and delete it
curl http://localhost:8080/employees/1
curl -X PATCH http://localhost:8080/employees/1 \
  -H 'Content-Type: application/json' \
  -d '{"email":"ada.lovelace@example.com"}'
curl -X DELETE http://localhost:8080/employees/1
```

A `201` on the `POST` and the new employee in the list show that the application can write to its database. With the `postgres` and `iam` profiles a `500` on `/employees` while the health check says `UP` usually means the table could not be created; look for `Error executing DDL` in the startup log.

When the application runs under a context path (for example `SERVER_SERVLET_CONTEXT_PATH=/api`), put that path in front: `http://localhost:8080/api/employees`, `http://localhost:8080/api/actuator/health`.

### Testing on AWS

When the application runs behind an internal load balancer it has no public address. You can still reach it from your own machine through a host inside the VPC that is managed by Systems Manager (a bastion), without opening any port to the internet.

You need the AWS CLI with the [Session Manager plugin](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html), credentials that may start a session on the bastion, and a bastion that is allowed to reach the load balancer on its listener port.

Open a tunnel and leave it running:

```
aws ssm start-session --target <bastion instance id> \
  --document-name AWS-StartPortForwardingSessionToRemoteHost \
  --parameters host=<internal load balancer DNS name>,portNumber=80,localPortNumber=8080
```

The load balancer is now available on `localhost:8080`, so the commands above work unchanged from a second terminal. Add the context path when the load balancer routes on one:

```
curl http://localhost:8080/api/actuator/health
curl http://localhost:8080/api/employees
```

Use `portNumber=443` and `curl -k https://localhost:8080/...` when the load balancer only listens on HTTPS; `-k` is needed because the certificate is not issued for `localhost`.

You can also run `curl` on the bastion itself:

```
aws ssm start-session --target <bastion instance id>
curl http://<internal load balancer DNS name>/api/employees
```

When a request fails, the reason is in the container's output. On ECS that is the **Logs** tab of the task, or the task's log stream in CloudWatch Logs; the last `Caused by` line of a stack trace is usually the root cause.
