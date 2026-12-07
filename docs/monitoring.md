# Наблюдаемость стенда

Prometheus опрашивает `/actuator/prometheus` на каждом Ready-поде с `app=sentiment-api`. Роль имеет право только читать поды в namespace `sentiment`. Grafana подключается к сервису Prometheus внутри кластера. Оба интерфейса доступны только через локальный port-forward.

Сначала разверните приложение по README. Создайте отдельный секрет `grafana-admin` с ключом `admin-password` в учебном namespace. Не добавляйте пароль в Git:

```sh
(
  umask 077
  secret_file=$(mktemp)
  trap 'rm -f "$secret_file"' EXIT
  printf 'Введите пароль Grafana: '
  stty -echo
  IFS= read -r password
  stty echo
  printf '\n'
  test -n "$password" || exit 1
  printf '%s' "$password" > "$secret_file"
  kubectl -n sentiment create secret generic grafana-admin --from-file=admin-password="$secret_file"
)
kubectl apply -f k8s/monitoring/
kubectl -n sentiment rollout status deploy/prometheus --timeout=180s
kubectl -n sentiment rollout status deploy/grafana --timeout=180s
```

В двух отдельных терминалах:

```sh
kubectl -n sentiment port-forward --address=127.0.0.1 svc/prometheus 9090:9090
kubectl -n sentiment port-forward --address=127.0.0.1 svc/grafana 3000:3000
```

В Prometheus на `http://127.0.0.1:9090/targets` число целей UP должно совпасть с числом готовых реплик. После нескольких запросов к sentiment API подождите 2–3 интервала сбора. В Grafana (`http://127.0.0.1:3000`, пользователь `admin`) откройте **Course project → Sentiment API | Kubernetes**. Проверьте частоту HTTP, среднюю и p95 задержку, прогнозы по классам и состояние целей. До поступления запросов задержка может не отображаться. HPA использует Kubernetes Metrics API независимо от Prometheus.

Данные хранятся во временных томах. Перед сдачей нужны настоящие скриншоты и стендовый прогон; синтаксическая проверка YAML не заменяет их.
