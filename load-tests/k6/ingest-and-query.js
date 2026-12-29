import http from 'k6/http';
import { check, sleep } from 'k6';
import { randomSeed } from 'k6';

randomSeed(42);

export const options = {
  stages: [
    { duration: '30s', target: 10 },
    { duration: '2m', target: 10 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<800'],
  },
};

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const TOKEN = __ENV.TOKEN || '';
const ORG = __ENV.ORG_ID || 'org-loadtest';
const SOURCE = __ENV.SOURCE_ID || 'src-loadtest';

function headers(idempotencyKey) {
  const h = {
    'Content-Type': 'application/json',
    'Authorization': `Bearer ${TOKEN}`,
  };
  if (idempotencyKey) h['Idempotency-Key'] = idempotencyKey;
  return { headers: h };
}

export default function () {
  const key = `k6-${__VU}-${__ITER}-${Date.now()}`;
  const payload = JSON.stringify({
    sourceId: SOURCE,
    organizationId: ORG,
    type: 'ORDER_CREATED',
    payload: { amount: 10.5, currency: 'BRL', seq: __ITER },
  });

  const ingest = http.post(`${BASE}/api/v1/events`, payload, headers(key));
  check(ingest, {
    'ingest accepted (202/200)': (r) => r.status === 202 || r.status === 200,
    'ingest not server error': (r) => r.status < 500,
  });

  const overview = http.get(`${BASE}/api/v1/dashboards/overview`, headers());
  check(overview, {
    'overview ok/auth': (r) => r.status === 200 || r.status === 401 || r.status === 403,
  });

  sleep(1);
}