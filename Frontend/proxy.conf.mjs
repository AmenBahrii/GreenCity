// "npm start" only: forwards /api to the gateway, as nginx does in Docker.
// The port is GATEWAY_PORT from Backend/.env, or 8080.
import { existsSync, readFileSync } from 'node:fs';

const envFile = new URL('../Backend/.env', import.meta.url);
const env = existsSync(envFile) ? readFileSync(envFile, 'utf8') : '';
const port = env.match(/^GATEWAY_PORT=(\d+)/m)?.[1] ?? '8080';

export default { '/api': { target: `http://localhost:${port}`, secure: false } };
