export const environment = {
  production: true,
  apiUrl: 'http://foksuflow-alb-489745050.eu-north-1.elb.amazonaws.com', // ← Kein / am Ende
  services: {
    auth: '/auth',
    planner: '/api/v1/plans',
    notification: '/api/v1/notifications',
    focus: '/api/v1/focus-blocks',
    reflection: '/api/v1/reflections',
    preferences: '/api/v1/preferences',
    analytics: '/api/v1/analytics'
  },
  postgres: {
    jdbc: 'jdbc:postgresql://localhost:5432/fokusflow',
    psql: 'psql -h localhost -p 5432 -U fokusflow'
  },
  kafka: {
    hostBootstrap: 'localhost:9093',
    containerNetwork: 'kafka:9092'
  },
  zookeeper: 'localhost:2181'
};