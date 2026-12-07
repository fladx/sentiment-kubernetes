# Архитектура учебного стенда

```mermaid
flowchart LR
  user["Клиент"] -->|"GET /api/sentiment"| ingress["Ingress /api"]
  user -. "альтернативный вход" .-> service["Service LoadBalancer"]
  ingress --> service
  service --> pods["Deployment: 3+ реплики Spring Boot"]
  pods -->|"Micrometer: /actuator/prometheus"| prom["Prometheus"]
  prom --> grafana["Grafana"]
  metrics["Kubernetes Metrics API"] --> hpa["CPU HPA: 3–6 реплик"]
  hpa -->|"меняет число реплик"| pods
```

Для локального LoadBalancer нужен доступ с хоста (например, minikube tunnel). HPA рассчитывается по CPU относительно requests, Prometheus собирает прикладные метрики отдельно. Маршрут Ingress не публикует Actuator. Внутренние URL мониторинга и контроллера не предназначены для доступа из Интернета.
