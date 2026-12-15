# Running ApplyPilot on Kubernetes (local: kind / minikube / Docker Desktop)

## 1. Build the image
```powershell
docker build -t applypilot:0.1.0 .
```
Make the image visible to your cluster (pick the one you use):
```powershell
kind load docker-image applypilot:0.1.0          # kind
minikube image load applypilot:0.1.0             # minikube
# Docker Desktop's built-in Kubernetes (kubeadm mode) sees local images already
```

## 2. Create the namespace and the Secret
```powershell
kubectl apply -f k8s/namespace.yaml

$jwt = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
kubectl create secret generic applypilot-secrets -n applypilot `
  --from-literal=POSTGRES_PASSWORD='pick-a-strong-password' `
  --from-literal=JWT_SECRET=$jwt
```

## 3. Deploy
```powershell
kubectl apply -k k8s/
kubectl get pods -n applypilot -w
```
Expected: `postgres-0` Ready, then two `applypilot-api-...` pods Ready (the first start takes ~30-60 s: JVM + Flyway).

## 4. Try it
```powershell
kubectl port-forward -n applypilot svc/applypilot-api 8080:8080
# in another terminal:
curl http://localhost:8080/actuator/health
```
Then run your Postman collection against `http://localhost:8080`.

## Troubleshooting
| Symptom | Check |
|---|---|
| `ErrImagePull` / `ImagePullBackOff` | Image not loaded into the cluster (step 1), or tag mismatch with `app.yaml` |
| `CreateContainerConfigError` | The Secret doesn't exist yet or has different key names |
| API pods restart, log says `password authentication failed` | `POSTGRES_PASSWORD` in the Secret changed after Postgres first started; delete the PVC (`kubectl delete pvc data-postgres-0 -n applypilot`) and the StatefulSet pod, or use the original password |
| Log says `Illegal base64 character` | `JWT_SECRET` is not valid Base64 |
| Pods Ready but 401 on everything | Expected: only `/auth/**` and `/actuator/health` are public |

`kubectl logs -n applypilot deploy/applypilot-api` and `kubectl describe pod -n applypilot <pod>` answer most questions.

## Clean up
```powershell
kubectl delete namespace applypilot   # also deletes the database volume
```
