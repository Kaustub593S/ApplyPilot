import http from 'k6/http';
import {check} from 'k6';

export const options = {
    stages: [{duration: '30s', target: 20}, {duration: '1m', target: 20}, {duration: '10s', target: 0}],
    thresholds: {http_req_failed: ['rate<0.01'], http_req_duration: ['p(95)<300']},
};

const BASE = __ENV.BASE || 'http://localhost:8080';

export function setup() {
    const creds = JSON.stringify({email: `load-${Date.now()}@test.com`, password: 'StrongPass123'});
    const h = {headers: {'Content-Type': 'application/json'}};
    http.post(`${BASE}/auth/register`, creds, h);
    const res = http.post(`${BASE}/auth/login`, creds, h);
    return {token: res.json('accessToken')};
}

export default function (data) {
    const res = http.get(`${BASE}/jobs`, {headers: {Authorization: `Bearer ${data.token}`}});
    check(res, {'status 200': (r) => r.status === 200});
}