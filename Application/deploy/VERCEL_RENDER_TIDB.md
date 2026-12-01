# Free hosting: Vercel + Render + TiDB Cloud

| Part | Service (free plan) | Notes |
|---|---|---|
| Angular frontend | **Vercel** (Hobby) | Serves the app and forwards `/api/*` to Render, so the browser only talks to one site. Hobby is for non-commercial use. |
| Spring Boot API | **Render** (Free web service, Docker) | Sleeps after 15 minutes without traffic. The next visit wakes it, which takes **about 2 minutes**; the login page shows a "Waking up the server" message meanwhile. |
| Database | **TiDB Cloud Starter** | MySQL-compatible. The app's migrations, foreign key and queries were tested against TiDB v8.5. |

All three have free plans; if any sign-up asks for a card, it is for verification and the free plan stays free. Total setup time is about 30 minutes. Do the steps **in this order**, because each one needs a value from the previous one.

## 1. Database: TiDB Cloud Starter

1. Sign up at <https://tidbcloud.com> and create a **Starter** cluster (free). Choose **AWS us-east-1 (N. Virginia)** so it's close to the Render region in `render.yaml`.
2. Open the cluster, click **Connect**, choose **Java / Connector/J**, and click **Generate password**. Copy the password now; it is shown only once.
3. Note the **host** (like `gateway01.us-east-1.prod.aws.tidbcloud.com`), **port** `4000`, and **user** (like `xxxxxxxx.root`).

You don't need to create a database or tables; the API creates them on first start.

## 2. API: Render

1. Sign up at <https://render.com> with your GitHub account.
2. **New → Blueprint**, select the `Globus-Medical-Employee-Management` repository. Render reads [`render.yaml`](../../render.yaml) and proposes the `globus-employee-api` service on the **Free** plan.
3. Fill in the values it asks for:

   | Key | Value |
   |---|---|
   | `SPRING_DATASOURCE_URL` | `jdbc:mysql://<TiDB host>:4000/employee_db?sslMode=VERIFY_IDENTITY&createDatabaseIfNotExist=true&serverTimezone=UTC` |
   | `SPRING_DATASOURCE_USERNAME` | TiDB user (`xxxxxxxx.root`) |
   | `SPRING_DATASOURCE_PASSWORD` | TiDB password |
   | `APP_ADMIN_PASSWORD` | A strong password for `av.chen` (10+ characters). **Save it.** |
   | `APP_READONLY_PASSWORD` | Optional; only used if you set `APP_READONLY_ENABLED=true` |
   | `CORS_ALLOWED_ORIGINS` | Leave as `https://placeholder.vercel.app` for now; you'll set it in step 4 |

   `JWT_SECRET` is generated automatically.
4. Click **Apply**. The first build and start take about 5–8 minutes. When the service shows **Live**, open `https://<service-url>/api/health`; it should return `{"status":"UP"}`.
5. Copy the service URL. If it isn't exactly `https://globus-employee-api.onrender.com` (Render adds a suffix when the name is taken), edit the `destination` in [`Application/frontend/vercel.json`](../frontend/vercel.json) to match, commit, and push.

## 3. Frontend: Vercel

1. Sign up at <https://vercel.com> with your GitHub account.
2. **Add New → Project**, import the repository.
3. Set **Root Directory** to `Application/frontend`. The framework (Angular), build command and output directory come from [`vercel.json`](../frontend/vercel.json).
4. Click **Deploy**. When it finishes, copy the production URL, like `https://globus-medical-employee-management.vercel.app`.

## 4. Connect them

In Render → `globus-employee-api` → **Environment**, set `CORS_ALLOWED_ORIGINS` to the Vercel URL from step 3 and save. Render redeploys automatically.

Open the Vercel URL and sign in as `av.chen` with your `APP_ADMIN_PASSWORD`. If the server was asleep, the login page says so and enables **Sign in** once it's ready.

## Optional: copy your local data

The hosted database starts with no employees. To copy your local ones, dump them from Docker and load them into TiDB *before* the API's first start (or empty the TiDB database first):

```powershell
docker exec employee-management-mysql sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --no-tablespaces --set-gtid-purged=OFF "$MYSQL_DATABASE"' > employee_db.sql
docker run --rm -i mysql:8.4 mysql -h <TiDB host> -P 4000 -u <TiDB user> -p<TiDB password> --ssl-mode=REQUIRED -e "CREATE DATABASE IF NOT EXISTS employee_db"
Get-Content employee_db.sql | docker run --rm -i mysql:8.4 mysql -h <TiDB host> -P 4000 -u <TiDB user> -p<TiDB password> --ssl-mode=REQUIRED employee_db
```

## Updating

Push to `main` and both platforms redeploy on their own: Vercel rebuilds the frontend, and Render rebuilds the API when anything under `Application/backend` changes. Flyway applies new migrations on startup.

## Good to know

- **Cold starts:** the first visit after 15 idle minutes waits about 2 minutes. Anything opened during that time shows "The server is starting up…". To avoid this for a demo, open the site a couple of minutes beforehand.
- **Render's free hours:** 750 instance-hours a month, which covers one service running continuously.
- **TiDB differences:** text is compared case-sensitively and `CHECK` constraints are parsed but not enforced by default. The app validates the same rules itself, and department names are matched case-insensitively in code, so behaviour is the same as on MySQL.
