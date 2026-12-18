# Installing blog-cms

This guide takes you from an empty server to a running blog with your own admin account.
It takes about ten minutes. For all options and day-to-day operation (reverse proxies,
site modes, backups, updates) see the [deployment reference](deployment.md).

What you get: one container with the website, the admin and the API, a PostgreSQL database
and, if you want HTTPS, [Caddy](https://caddyserver.com/), which gets and renews the
certificate on its own.

## 1. What you need

* **A server** with a 64-bit Linux (x86_64 or ARM64, e.g. a Raspberry Pi 4/5), with
  SSH access and `sudo`.
  * **Memory:** after startup the app uses about 450 MB and PostgreSQL about 60 MB.
    Plan for at least 1 GB of RAM; 2 GB is recommended.
  * **Disk:** about 1 GB for the images, plus space for your media and backups.
* **Docker Engine with the Compose plugin** (step 2).
* **For HTTPS:** a domain (e.g. `example.com`) whose DNS record points to the server, and
  ports 80 and 443 reachable from the internet.

Just want to try it on your own computer? You only need Docker; see
[Trying it locally](#trying-it-locally).

## 2. Prepare the server

### Install Docker

Follow the official guide for your distribution:
<https://docs.docker.com/engine/install/>. On Debian and Ubuntu it boils down to:

```bash
curl -fsSL https://get.docker.com -o get-docker.sh
sudo sh get-docker.sh
```

To use Docker without `sudo`, add your user to the `docker` group, then log out and in
again:

```bash
sudo usermod -aG docker "$USER"
```

Check that both parts work:

```bash
docker --version
docker compose version
```

### Point your domain to the server

At your DNS provider, create an `A` record (IPv4) and, if the server has one, an `AAAA`
record (IPv6) for your domain, pointing to the server's address. Check it from any
computer:

```bash
nslookup example.com
```

It can take a few minutes until the change is visible. Caddy can only get a certificate
once the domain resolves to the server.

### Open the firewall

Ports 80 and 443 must be open (80 is needed to get the certificate). With `ufw`:

```bash
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443
sudo ufw enable
```

With a cloud provider, also check its firewall or security group.

## 3. Run the installer

Change to the directory where blog-cms should live, e.g. your home directory, and run:

```bash
curl -fsSL https://github.com/baldur4464/blog-cms/releases/latest/download/install.sh -o install.sh
sh install.sh
```

The installer belongs to the release, so it always installs exactly that version. It is a
short shell script; you can read it before you run it.

It asks two questions:

| Question | Answer |
|---|---|
| Domain of the website | your domain, e.g. `example.com` |
| HTTPS with an automatic certificate? | `yes` (default for a domain) |

Then it:

1. creates the directory `blog-cms` with `docker-compose.yml`, `backup.sh` and `restore.sh`,
2. writes `.env` with random passwords and keys (only readable by you),
3. downloads the images and starts the containers,
4. waits until blog-cms is ready and prints a link:

```text
==> blog-cms is running

  Open the setup wizard to create your admin account:

    https://example.com/admin/setup?token=Xy3…
```

If something goes wrong, the installer stops with a message; see
[Troubleshooting](#troubleshooting). Running it again is safe: it never overwrites an
existing installation.

## 4. Create your admin account

Open the link from the installer in your browser. The first visit can take a few seconds,
because Caddy requests the certificate then.

The setup wizard has three steps:

1. **Welcome:** the setup token is already filled in from the link.
2. **Admin account:** user name, email and password (at least 8 characters). The language
   you use in the wizard becomes your admin language.
3. **Website:** the name of your site and an optional tagline.

After that you are signed in. The wizard closes for good once the first account exists;
from now on you sign in at `https://example.com/admin/`.

Lost the link? The token is in `.env`:

```bash
grep SETUP_TOKEN ~/blog-cms/.env
```

## 5. First steps

The website is live at `https://example.com/` with the default theme. In the admin:

* **Settings:** site name, tagline and logo; under *Search engines* the settings for
  sitemaps and search engine indexing.
* **Pages:** create your home page from sections (hero, text, image + text, gallery, latest posts …)
  and click *Set as home*.
* **Menus:** links for the header and footer of the website.
* **Posts**, **Categories** and **Tags:** your blog. Posts go through
  *Draft → Review → Published*.
* **Media:** upload images; you can also drag them straight into the editor.
* **Users:** invite more people as `EDITOR` or `AUTHOR`.
* **Appearance → Themes:** install other themes as ZIP files.

## 6. Keep it running

All commands run in the installation directory (`cd ~/blog-cms`):

| Task | Command |
|---|---|
| Status | `docker compose ps` |
| Logs | `docker compose logs -f app` |
| Restart | `docker compose restart app` |
| Stop / start | `docker compose stop` / `docker compose up -d` |
| Backup | `./backup.sh` |
| Update | `./backup.sh && docker compose pull && docker compose up -d` |

* **Backups:** set up a daily backup and copy it to another machine. See
  [Backups](deployment.md#backups); restore with `./restore.sh`. Keep a copy of `.env` in a
  safe place too: it holds your passwords and keys.
* **Updates:** when a new version is out, admins see a notice in the admin with a link to
  the release notes. Read them, then run the update command above. Details, such as
  switching to the next minor version: [Updates](deployment.md#updates).

## Other setups

### Trying it locally

On Linux or macOS with Docker, run the installer and answer `localhost` to the first
question; then open the printed `http://localhost/admin/setup?token=…` link. If port 80 is
taken, enter another port, e.g. `8080`.

On Windows with Docker Desktop, run the installer inside WSL, or set it up by hand as
described in [By hand](deployment.md#by-hand).

### Without HTTPS on your network

Answer with the address of the machine, e.g. `http://192.168.1.10`, and `no` for HTTPS.
The installer then makes the session cookie work over plain HTTP. Passwords travel
unencrypted that way, so only do this on a network you trust, never on the internet.

### Behind your own reverse proxy

If nginx, Traefik or another proxy already handles HTTPS on the server:

* domain: `https://example.com` (with `https://`),
* HTTPS: `no`,
* port: `127.0.0.1:8080`, so only the proxy can reach blog-cms.

Then forward the domain to `127.0.0.1:8080`. The proxy must send `X-Forwarded-For` and
`X-Forwarded-Proto` and allow uploads of 21 MB; see [Reverse proxy](deployment.md#reverse-proxy).

### Without the installer

All steps by hand, and installing a specific version: [Installation](deployment.md#installation).
To run it non-interactively, e.g. from a provisioning script, pass the answers as
environment variables:

```bash
BLOGCMS_DOMAIN=example.com BLOGCMS_HTTPS=yes sh install.sh
```

## Troubleshooting

**`Docker is not installed` / `the Docker Compose plugin is missing`**
Install Docker as in [step 2](#install-docker); the Compose plugin comes with it.

**`cannot reach the Docker daemon`**
Start Docker (`sudo systemctl start docker`), or run the installer with `sudo`, or add your
user to the `docker` group and log in again.

**`… .env already exists`**
blog-cms is already installed in that directory. To update it, see [step 6](#6-keep-it-running);
to install a second copy, run the installer in another directory.

**`the app did not start`**
The installer prints the last log lines. More with `docker compose logs app`. A common cause
is too little memory; check with `free -h`.

**The browser shows a certificate error, or the page does not load over HTTPS**
The domain must point to this server and ports 80 and 443 must be open. Check with
`nslookup example.com` and look at `docker compose logs caddy`. Caddy retries on its own;
after fixing DNS or the firewall, run `docker compose restart caddy`.

**Port 80 or 443 is already in use**
Another web server is running (often Apache or nginx). Stop it, or put blog-cms
[behind it](#behind-your-own-reverse-proxy).

**The setup wizard says the token is wrong**
Use the complete link, or copy `SETUP_TOKEN` from `.env`. After 10 wrong attempts per
minute the wizard blocks for a minute.

**Signed out after every page reload**
The session cookie only works over HTTPS (and on `localhost`). Use HTTPS, or for a test on
your network set `COOKIE_SECURE=false` in `.env` and run `docker compose up -d`.

**The admin says the website address (`SITE_PUBLIC_URL`) is not configured**
The installer sets it; for a manual setup, set `SITE_PUBLIC_URL=https://example.com` in
`.env` and run `docker compose up -d`.

## Uninstalling

```bash
cd ~/blog-cms
docker compose down -v
```

`-v` deletes the database, all media and the certificates; take a backup first if you might
need them. Then delete the directory.
