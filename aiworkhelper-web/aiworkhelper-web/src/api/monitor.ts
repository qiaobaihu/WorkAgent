import { useUserStore } from '@/stores/user'

export interface ActuatorHealth {
  status: string
  components?: Record<string, ActuatorHealth>
  details?: Record<string, unknown>
}

export interface MetricMeasurement {
  statistic: string
  value: number
}

export interface ActuatorMetric {
  name: string
  description?: string
  baseUnit?: string
  measurements: MetricMeasurement[]
  availableTags?: Array<{
    tag: string
    values: string[]
  }>
}

const getBaseURL = () => {
  return import.meta.env.MODE === 'development'
    ? ''
    : (import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8888')
}

const actuatorFetch = async <T>(path: string): Promise<T> => {
  const userStore = useUserStore()
  const response = await fetch(`${getBaseURL()}/actuator${path}`, {
    headers: {
      ...(userStore.token ? { Authorization: `Bearer ${userStore.token}` } : {})
    }
  })

  if (!response.ok) {
    throw new Error(`Actuator request failed: ${response.status}`)
  }

  return response.json()
}

export function getHealth(): Promise<ActuatorHealth> {
  return actuatorFetch<ActuatorHealth>('/health')
}

export function getMetric(name: string): Promise<ActuatorMetric> {
  return actuatorFetch<ActuatorMetric>(`/metrics/${name}`)
}
