# Сервис анализа тональности в Kubernetes

Учебный проект по оркестрации и контейнеризации. REST-сервис на Java 21 и Spring Boot 3.5 принимает русские и английские фразы и возвращает `positive`, `negative` или `neutral`. Анализ словарный: сервис не распознаёт иронию и сложные отрицания.

## Запуск приложения

```bash
mvn verify
java -jar target/sentiment-api-1.0.0.jar
```

```bash
curl --get --data-urlencode 'text=Отлично!' http://localhost:8080/api/sentiment
# {"sentiment":"positive"}
curl http://localhost:8080/actuator/health
```

Пустой текст или текст длиннее 4 000 символов возвращает HTTP 400. Метрики доступны по `/actuator/prometheus`.

## Kubernetes

```bash
docker build -t sentiment-api:1.0.0 .
docker image inspect -f '{{.Size}}' sentiment-api:1.0.0

minikube start --driver=docker --cpus=4 --memory=8192
minikube addons enable ingress
minikube addons enable metrics-server
minikube image load sentiment-api:1.0.0

kubectl create namespace sentiment
kubectl -n sentiment apply -f k8s/app/all.yaml
kubectl -n sentiment rollout status deployment/sentiment-api --timeout=300s
kubectl -n sentiment get deploy,pods,svc,ingress,hpa
```

Deployment запускает 3 реплики. Service типа LoadBalancer направляет трафик на Ready-поды. Ingress принимает `Host: sentiment.local` и путь `/api`. Для проверки LoadBalancer в Minikube запустите `minikube tunnel` в отдельном терминале. HPA использует CPU из Metrics API: цель 60% от CPU request, диапазон 3–6 реплик.

## Prometheus и Grafana

```bash
kubectl -n sentiment create secret generic grafana-admin \
  --from-literal=admin-password="$(openssl rand -hex 18)"
kubectl apply -f k8s/monitoring/
kubectl -n sentiment port-forward svc/grafana 3000:3000
```

Пользователь Grafana: `admin`. Используйте пароль, который только что записали в Secret. Prometheus собирает метрики с готовых pod. Дашборд Grafana показывает загрузку сервиса, задержки и число предсказаний. См. также [архитектуру](docs/architecture.md) и [мониторинг](docs/monitoring.md).

## Что проверено

7 декабря 2026 года в одноядерной песочнице KillerCoda на Minikube контейнер linux/amd64 занял 98 923 258 байт по `docker image inspect`. Три Maven-теста прошли. LoadBalancer и Ingress вернули HTTP 200; неправильный Host на Ingress вернул 404. При тесте через Kubernetes Service получено 6 061 успешных HTTP-ответов за 95,44 с, ошибок не было. HPA поднял число реплик с 3 до 6, все шесть достигли Ready. Prometheus и Grafana работали.

Для этого прогона уменьшались только CPU requests: 20m для каждой реплики приложения, Prometheus и Grafana, 35m для Ingress и 30m для Metrics Server. В репозитории сохранены обычные настройки для стенда с 4 CPU и 8 ГБ. Прогон на одном узле не подтверждает устойчивость к отказу узла.
