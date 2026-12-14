**Edwin Giovanni Castro Rosero**  
Maestría en Arquitectura de Software  
Universidad de La Sabana

# Actividad-3-Trabajo-K8S

Microservicio en Java (Spring Boot) que comprime archivos PDF, empaquetado con Docker, desplegado en Kubernetes local con un chart de Helm y gestionado con ArgoCD. Tiene un pipeline de CI/CD en GitHub Actions que construye y despliega cada vez que se hace commit en `main`.

## Estructura

```
app/                      Microservicio (Java 21 + Spring Boot + Apache PDFBox)
  src/main/...            Codigo fuente
  src/test/...            Pruebas unitarias
  Dockerfile              Imagen en dos etapas (Maven -> JRE)
helm/microservicio/       Chart de Helm
  values.yaml             Valores por defecto
  values-dev.yaml         Overrides del entorno dev
  values-prod.yaml        Overrides del entorno prod
argocd/                   Aplicaciones de ArgoCD (dev y prod)
k8s/kind-config.yaml      Cluster local con kind
scripts/                  Scripts para montar el cluster y desplegar a mano
.github/workflows/        Pipeline CI/CD y promocion a prod
```

## 1. Microservicio

Recibe un PDF, recorre las imagenes de cada pagina y las vuelve a guardar como JPEG con menor calidad (y mas pequenas si son muy grandes). Las imagenes con transparencia no se tocan. Si el resultado pesa mas que el original, devuelve el original.

| Metodo | Ruta | Descripcion |
|--------|------|-------------|
| GET | `/` | Informacion del servicio: entorno, version y pod que responde |
| GET | `/health` | Liveness probe |
| GET | `/ready` | Readiness probe |
| POST | `/api/compress` | Recibe el PDF en el campo `file` y devuelve el PDF comprimido. Parametro opcional `quality` (0.1 a 1.0) |

La configuracion se lee de variables de entorno (`APP_ENV`, `APP_MESSAGE`, `COMPRESSION_QUALITY`, `MAX_FILE_SIZE`), que en Kubernetes vienen de un ConfigMap del chart.

Ejemplo:

```bash
curl -F "file=@documento.pdf" -F quality=0.5 http://localhost:8081/api/compress -o comprimido.pdf -D -
```

En las cabeceras `X-Original-Size` y `X-Compressed-Size` se ve cuanto se redujo. En mis pruebas un PDF de 3,39 MB quedo en 204 KB.

## 2. Docker

```bash
docker build -t pdf-compressor:local app
docker run -p 8080:8080 pdf-compressor:local
```

El Dockerfile compila con Maven en una primera etapa y la imagen final solo lleva el JRE y el `.jar`. Corre con un usuario sin privilegios (UID 10001).

## 3. Chart de Helm

`values.yaml` tiene los valores por defecto y cada entorno sobrescribe solo lo que cambia:

| | default | dev | prod |
|---|---|---|---|
| Replicas | 1 | 1 | 3 |
| Memoria (request / limit) | 256Mi / 512Mi | 256Mi / 512Mi | 384Mi / 768Mi |
| Calidad de compresion | 0.5 | 0.6 | 0.5 |
| Tamano maximo de PDF | 25MB | 25MB | 50MB |
| Service | ClusterIP | NodePort 30081 | NodePort 30082 |
| Tag de imagen | latest | lo pone el pipeline | se promueve desde dev |

El Deployment usa RollingUpdate sin caida (`maxUnavailable: 0`), probes de salud y un checksum del ConfigMap para que los pods se reinicien cuando cambia la configuracion.

```bash
helm lint helm/microservicio -f helm/microservicio/values-dev.yaml
helm template pdf helm/microservicio -f helm/microservicio/values-prod.yaml
```

## 4. Despliegue en Kubernetes local

Requisitos: Docker Desktop, kind, kubectl y helm.

```powershell
# Crea el cluster "actividad3"
kind create cluster --config k8s/kind-config.yaml

# Despliegue manual con Helm (construye la imagen, la carga en kind e instala el chart)
.\scripts\deploy-helm-local.ps1
```

## 5. ArgoCD

```powershell
.\scripts\setup-cluster.ps1
```

El script instala ArgoCD, deja la interfaz en https://localhost:8443 (usuario `admin`), configura que revise el repo cada 60 segundos y crea dos aplicaciones:

- `pdf-compressor-dev` -> namespace `pdf-dev`, usa `values.yaml` + `values-dev.yaml`
- `pdf-compressor-prod` -> namespace `pdf-prod`, usa `values.yaml` + `values-prod.yaml`

Las dos apuntan a la rama `main` de este repositorio y tienen sincronizacion automatica con `prune` y `selfHeal`, o sea que si se cambia algo a mano en el cluster ArgoCD lo devuelve a lo que dice Git.

- Dev: http://localhost:8081
- Prod: http://localhost:8082

## 6. CI/CD

Como el cluster es local, GitHub Actions no puede conectarse a el. Por eso use el enfoque GitOps: el pipeline actualiza el repositorio y ArgoCD es quien despliega.

```
commit en main -> pruebas (mvn test) + helm lint
               -> build de la imagen y push a ghcr.io (tag = SHA corto del commit)
               -> el pipeline cambia image.tag en values-dev.yaml y hace commit
               -> ArgoCD detecta el cambio y despliega en pdf-dev
```

Para pasar a produccion se ejecuta a mano el workflow **Promover a prod** (pestana Actions). Copia el tag de dev a `values-prod.yaml` y ArgoCD lo despliega en `pdf-prod`. Asi a prod solo llegan imagenes que ya se probaron en dev.

## Comandos utiles

```bash
kubectl get applications -n argocd
kubectl get pods -n pdf-dev
kubectl get pods -n pdf-prod
kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}"
```
