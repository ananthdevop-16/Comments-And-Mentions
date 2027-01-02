import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate, Trend } from 'k6/metrics';
import { mixed, heavy, nextEndpoint } from './workloads.js';

const base = (__ENV.BASE_URL || 'http://127.0.0.1:18081').replace(/\/+$/, '');
const workload = __ENV.WORKLOAD || 'smoke';
const vus = Number(__ENV.VUS || '1');
const duration = __ENV.DURATION || '1m';
const operations = { ...mixed, ...heavy };
if (!['smoke', 'mixed', 'wide', 'deep'].includes(workload)) {
  throw new Error('WORKLOAD must be smoke, mixed, wide or deep');
}
if (!Number.isSafeInteger(vus) || vus < 1) throw new Error('VUS must be a positive integer');
if (!/^https?:\/\/[^/?#@\s]+$/.test(base)) throw new Error('BASE_URL must be an origin without /api');

const endpoints = workload === 'smoke' ? Object.keys(operations)
  : workload === 'mixed' ? Object.keys(mixed) : [workload];
const requests = new Counter('business_requests');
const latency = new Trend('business_latency', true);
const errors = new Rate('business_errors');
const thresholds = {};
for (const endpoint of endpoints) {
  const selector = '{endpoint:' + endpoint + '}';
  const budget = endpoint === 'wide' ? 2500 : endpoint === 'deep' ? 1500 : 500;
  thresholds['business_requests' + selector] = ['count>0'];
  thresholds['business_errors' + selector] = ['rate<0.01'];
  // Expose per-endpoint timing during smoke without grading a single cold sample as a p95.
  thresholds['business_latency' + selector] = [
    workload === 'smoke' ? 'max<20000' : `p(95)<${budget}`,
  ];
}

export const options = {
  scenarios: {
    [workload]: workload === 'smoke'
      ? { executor: 'shared-iterations', vus: 1, iterations: endpoints.length, maxDuration: '2m' }
      : { executor: 'constant-vus', vus, duration },
  },
  maxRedirects: 0,
  thresholds,
  summaryTrendStats: ['avg', 'med', 'p(95)', 'max'],
  // Keep dynamic URLs and user IDs out of time-series labels.
  systemTags: ['status', 'method', 'name', 'scenario', 'check', 'expected_response'],
};

function params(token, endpoint) {
  return {
    headers: { Authorization: 'Bearer ' + token, Accept: 'application/json' },
    tags: { name: endpoint, endpoint },
    timeout: '20s',
  };
}

export function setup() {
  let token = (__ENV.JWT || '').trim();
  if (!token) {
    const username = __ENV.ADMIN_USERNAME;
    const password = __ENV.ADMIN_PASSWORD;
    if (!username || !password) throw new Error('Set JWT or ADMIN_USERNAME and ADMIN_PASSWORD');
    const login = http.post(base + '/api/auth/login', JSON.stringify({ username, password }), {
      headers: { 'Content-Type': 'application/json' }, tags: { name: 'login' }, timeout: '10s',
    });
    if (login.status !== 200) throw new Error('Login failed, HTTP ' + login.status);
    token = login.json('accessToken');
    if (!token) throw new Error('Login returned no accessToken');
  }
  const me = http.get(base + '/api/users/me', params(token, 'identity'));
  if (me.status !== 200 || me.json('role') !== 'ADMIN') {
    throw new Error('An authenticated ADMIN is required, HTTP ' + me.status);
  }
  return token;
}

export default function (token) {
  const endpoint = workload === 'smoke' ? endpoints[__ITER]
    : workload === 'mixed' ? nextEndpoint(__ITER) : workload;
  const operation = operations[endpoint]();
  const response = http.get(base + '/api' + operation.path, params(token, endpoint));
  const tags = { endpoint };
  let valid = false;
  if (response.status === 200) {
    try {
      valid = operation.valid(response.json());
    } catch {
      // Even HTTP 200 can carry incomplete JSON for a very deep thread.
      valid = false;
    }
  }
  const ok = check(response, {
    [endpoint + ' HTTP 200']: r => r.status === 200,
    [endpoint + ' valid payload']: () => valid,
  }, tags);
  requests.add(1, tags);
  latency.add(response.timings.duration, tags);
  errors.add(!ok, tags);
  if (!ok) console.warn(`${endpoint}: HTTP ${response.status}, valid payload: ${valid}`);
  sleep(0.5 + Math.random() * 1.5);
}
