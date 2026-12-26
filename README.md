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

### Releasing from the command line

```
./mvnw release:prepare
./mvnw release:perform
```

`release:prepare` sets the release version, commits, creates the tag `springboot.crud.sample-<version>`, moves to the next snapshot version and pushes all of that to GitHub. `release:perform` checks out the tag, builds it with the `release` profile (which signs the artifacts) and uploads the bundle to the Central Portal.

The upload is validated and then waits in the portal under *Deployments* until you click *Publish*. Set `autoPublish` to `true` in the plugin configuration in `pom.xml` to skip that manual step.

To check the release build without signing or uploading anything:
```
./mvnw clean deploy -Prelease -Dgpg.skip=true -DskipPublishing=true
```

Snapshots can be published with `./mvnw deploy`, after enabling snapshots for the namespace in the portal.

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

The `docker-publish` workflow (`.github/workflows/docker-publish.yml`) builds and pushes the multi-arch image. It runs for every `springboot.crud.sample-*` tag, so a `./mvnw release:prepare` triggers it, and it can be started by hand from the *Actions* tab.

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

