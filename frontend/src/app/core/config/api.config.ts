// All browser requests pass through the API Gateway (port 8085).
export const API_URLS = {
  gateway: 'http://localhost:8085/api',
  reports: 'http://localhost:8085/api/reports',
} as const;