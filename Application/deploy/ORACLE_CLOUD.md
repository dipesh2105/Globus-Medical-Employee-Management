# Free hosting on Oracle Cloud (Always Free)

This runs the whole stack (MySQL, API, nginx, and Caddy for HTTPS) on one Oracle Cloud **Always Free** ARM virtual machine. It costs nothing as long as you stay within the Always Free limits. It takes about 30 minutes, most of it in the Oracle console.

> **Limits to respect:** Always Free ARM (Ampere A1) is limited to **2 OCPUs and 12 GB RAM in total** (reduced from 4 / 24 in August 2026). If you go over, Oracle disables the instances. This app needs about 1.5 GB, so **1 OCPU / 6 GB** is plenty.

## 1. Create the account

1. Go to <https://cloud.oracle.com/free> and sign up.
2. Pick a **home region** close to your users. It can't be changed later, and Always Free ARM capacity only exists in your home region.
3. Enter your card on Oracle's page. It's used for identity verification only; Always Free resources are never charged.
4. **Do not** click "Upgrade to paid account" later. Staying on the free tier is what guarantees no charges.

## 2. Create the virtual machine

1. Console menu → **Compute → Instances → Create instance**.
2. **Name:** `employee-app`.
3. **Image and shape** → *Edit*:
   - Image: **Canonical Ubuntu 24.04** (not the "Minimal" variant).
   - Shape: **Ampere → VM.Standard.A1.Flex**, **1 OCPU, 6 GB memory**. Check that it's marked *Always Free-eligible*.
4. **Networking:** keep the default new virtual cloud network and public subnet, and make sure **Assign a public IPv4 address** is on.
5. **Add SSH keys:** choose **Generate a key pair for me** and click **Save private key**. Keep the downloaded `.key` file safe; it is the only way to log in.
6. Click **Create**. When the state is *Running*, copy the **Public IP address**.

*"Out of capacity" error?* Free ARM capacity is sometimes exhausted. Try another **availability domain** in the same screen, or try again later.

## 3. Open ports 80 and 443 in Oracle's network firewall

1. On the instance page, click the **subnet** link, then **Security Lists**, then **Default Security List**.
2. **Add Ingress Rules** twice, each with *Source CIDR* `0.0.0.0/0`, *IP protocol* TCP, and *Destination port range* `80`, then `443`.

The setup script opens the same ports in the VM's own firewall.

## 4. Connect and deploy

From PowerShell on your PC (replace the key path and IP):

```powershell
ssh -i C:\path\to\ssh-key.key ubuntu@YOUR_PUBLIC_IP
```

If SSH refuses the key with "unprotected private key file", run this once and try again:
`icacls C:\path\to\ssh-key.key /inheritance:r /grant:r "$($env:USERNAME):R"`.

Then on the server:

```bash
git clone https://github.com/dipesh2105/Globus-Medical-Employee-Management.git
cd Globus-Medical-Employee-Management/Application
bash deploy/oracle-setup.sh
```

The script asks for an email address (Let's Encrypt uses it for certificate notices). It then prints:

- **App URL:** `https://<your-ip-with-dashes>.sslip.io`. sslip.io is a free DNS service that maps that name to your IP, so you don't need to buy a domain.
- **Admin login:** `av.chen` and a generated password. **Save it**; it's stored only in `Application/.env` on the server.

The read-only demo account is disabled on the hosted instance. To enable it, set `APP_READONLY_ENABLED=true` in `.env`; its password is `APP_READONLY_PASSWORD`. Then rerun the script.

**Using your own domain instead:** point its DNS A record at the IP and run `DOMAIN=app.yourdomain.com bash deploy/oracle-setup.sh` (before `.env` exists, or edit `DOMAIN` in `.env` and rerun).

## Day-to-day

| Task | Command (in `Application/` on the server) |
|---|---|
| Deploy a new version | `git pull && bash deploy/oracle-setup.sh` |
| View logs | `sudo docker compose -f docker-compose.yml -f docker-compose.prod.yml logs -f` |
| Restart | `sudo docker compose -f docker-compose.yml -f docker-compose.prod.yml restart` |
| Back up the database | `sudo docker exec employee-management-mysql sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' > backup-$(date +%F).sql` |

## Troubleshooting

- **Browser can't connect:** check both firewalls. Is the security list rule from step 3 in place? Run `sudo iptables -L INPUT -n | head` and check that ports 80 and 443 show `ACCEPT`.
- **Certificate error on first visit:** Caddy may still be getting the certificate. Wait a minute and check `sudo docker logs employee-management-caddy`.
- **Idle-instance reclamation:** Oracle may reclaim Always Free instances that stay almost completely idle for 7 days. A running web app with occasional visits normally stays above that threshold.
