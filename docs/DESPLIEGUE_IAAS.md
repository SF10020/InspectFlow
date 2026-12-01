# Despliegue de los servicios web en IaaS

> **Implementación alternativa (opcional).** El backend predeterminado de InspectFlow es
> **Firebase (Authentication + Cloud Firestore)**, ver [FIREBASE.md](FIREBASE.md). Este documento
> aplica solo si compila la app con `inspectflow.backend=rest`.

Se despliega **una máquina virtual Ubuntu** con Docker Compose:
`Caddy (HTTPS 443) → API Spring Boot (8080, interna) → PostgreSQL (5432, interna)`.
Se documenta **Microsoft Azure** (Azure for Students no pide tarjeta y se activa con el correo
institucional); al final están los equivalentes para AWS y Google Cloud.

> Acciones que debe realizar usted: crear la cuenta/VM, copiar el proyecto y definir los secretos
> del archivo `.env`. Nunca suba `.env` a Git.

## 1. Crear la máquina virtual (Portal de Azure)

1. Portal → **Máquinas virtuales → Crear → Máquina virtual de Azure**.
2. Grupo de recursos: `rg-inspectflow` · Nombre: `vm-inspectflow` · Región: una permitida por su suscripción.
3. Imagen: **Ubuntu Server 24.04 LTS** (o 22.04) · Tamaño recomendado: **Standard_B2s** (2 vCPU, 4 GB).
   *B1s (1 GB) funciona gracias a la memoria de intercambio que crea el script, pero la primera
   compilación será lenta.*
4. Autenticación: **clave pública SSH** · usuario `azureuser`.
5. Puertos de entrada públicos: **SSH (22), HTTP (80), HTTPS (443)**.
6. Revisar y crear. Descargue la clave `.pem` si el portal la genera.
7. En el recurso *Dirección IP pública* de la VM, cambie la asignación a **Estática** (así el dominio no cambia).

Alternativa con Azure CLI:
```bash
az group create -n rg-inspectflow -l eastus
az vm create -g rg-inspectflow -n vm-inspectflow --image Ubuntu2404 --size Standard_B2s \
  --admin-username azureuser --generate-ssh-keys --public-ip-sku Standard
az vm open-port -g rg-inspectflow -n vm-inspectflow --port 80  --priority 1010
az vm open-port -g rg-inspectflow -n vm-inspectflow --port 443 --priority 1020
```

## 2. Preparar la VM

Desde PowerShell en Windows (ajuste la ruta de la clave y la IP):
```powershell
ssh -i C:\ruta\vm-inspectflow_key.pem azureuser@20.51.10.7
```
Copie el proyecto (desde su PC, en otra ventana de PowerShell):
```powershell
scp -i C:\ruta\vm-inspectflow_key.pem -r "C:\...\InspectFlow" azureuser@20.51.10.7:~/
```
*(o use `git clone` si subió el proyecto a un repositorio).*

En la VM:
```bash
cd ~/InspectFlow/deploy
bash setup-vm.sh      # instala Docker, crea swap de 2 GB y configura el firewall
exit                  # vuelva a entrar por SSH para aplicar el grupo docker
```

## 3. Configurar secretos y dominio

```bash
cd ~/InspectFlow/deploy
cp .env.example .env
openssl rand -base64 48      # copie el resultado en JWT_SECRET
nano .env
```
- `API_DOMAIN`: sin dominio propio use **sslip.io**: IP `20.51.10.7` → `20-51-10-7.sslip.io`
  (resuelve a su IP y permite un certificado Let's Encrypt válido).
- `DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`: valores propios y robustos.

## 4. Levantar los servicios

```bash
docker compose up -d --build        # la primera vez tarda varios minutos (compila con Maven)
docker compose ps
docker compose logs -f api          # espere "Started InspectFlowApiApplication"
curl https://20-51-10-7.sslip.io/api/health
```
Respuesta esperada: `{"status":"UP","database":"UP",...}`.
Swagger: `https://20-51-10-7.sslip.io/swagger-ui.html`.

## 5. Conectar la app

En `android/local.properties` (en su PC):
```properties
inspectflow.apiUrl.release=https://20-51-10-7.sslip.io/
inspectflow.apiUrl.debug=https://20-51-10-7.sslip.io/
```
Sincronice Gradle y vuelva a instalar la app. La URL activa aparece al pie del Login y del Perfil.

## 6. Operación

| Tarea | Comando (en `deploy/`) |
|---|---|
| Actualizar a una nueva versión | `git pull && docker compose up -d --build` (o vuelva a copiar con `scp`) |
| Ver logs | `docker compose logs -f api` |
| Respaldo de la BD | `./backup-db.sh` |
| Reiniciar | `docker compose restart` |
| Ahorrar crédito | Detenga (desasigne) la VM desde el portal cuando no la use |

**Evidencias para la entrega:** captura de la VM en el portal, `docker compose ps`, `/api/health`
y Swagger desde el navegador, y la app sincronizando contra el dominio público.

## Equivalentes en otras nubes

| Paso | AWS | Google Cloud |
|---|---|---|
| Servidor | EC2 `t3.small`, Ubuntu 24.04 | Compute Engine `e2-small`, Ubuntu 24.04 |
| Puertos | Security Group: 22, 80, 443 | Regla de firewall: `allow-http`, `allow-https` |
| IP fija | Elastic IP | Dirección IP externa estática |
| Resto | Pasos 2 a 6 idénticos | Pasos 2 a 6 idénticos |

*Alternativa gestionada (opcional):* usar Amazon RDS / Azure Database for PostgreSQL y apuntar
`DB_URL` a esa instancia, eliminando el servicio `db` del `docker-compose.yml`.
