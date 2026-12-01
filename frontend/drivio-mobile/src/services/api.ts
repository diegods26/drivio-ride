import { appConfig } from '../config';

export async function fetchHealth() {
  const response = await fetch(`${appConfig.apiUrl}/actuator/health`, {
    headers: { Accept: 'application/json' },
  });
  if (!response.ok) {
    throw new Error(`Health check failed (${response.status})`);
  }
  return response.json() as Promise<{ status: 'UP' | 'DOWN'; groups?: string[] }>;
}
