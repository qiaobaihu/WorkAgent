import request from '@/utils/request'
import { useUserStore } from '@/stores/user'
import type { AgentRun, AgentStep, ApiResponse, ChatRequest, ChatResponse, WsMessage } from '@/types'

export function chat(data: ChatRequest): Promise<ApiResponse<ChatResponse>> {
  return request({
    url: '/v1/chat',
    method: 'post',
    data
  })
}

export function ackChatMessage(messageId: string): Promise<ApiResponse<void>> {
  return request({
    url: `/v1/chat/ack/${messageId}`,
    method: 'post'
  })
}

export function getUnreadMessages(conversationId: string, limit = 50): Promise<ApiResponse<WsMessage[]>> {
  return request({
    url: '/v1/chat/unread',
    method: 'get',
    params: {
      conversationId,
      limit
    }
  })
}

export async function streamChat(
  data: ChatRequest,
  handlers: {
    onChunk: (chunk: string) => void
    onDone?: () => void
    onError?: (error: unknown) => void
  }
): Promise<void> {
  const userStore = useUserStore()
  const baseURL = import.meta.env.MODE === 'development'
    ? ''
    : (import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8888')
  const response = await fetch(`${baseURL}/v1/chat/stream`, {
    method: 'POST',
    headers: {
      'Accept': 'text/event-stream',
      'Content-Type': 'application/json;charset=utf-8',
      ...(userStore.token ? { Authorization: `Bearer ${userStore.token}` } : {})
    },
    body: JSON.stringify(data)
  })

  if (!response.ok || !response.body) {
    throw new Error(`SSE request failed: ${response.status}`)
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  try {
    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })
      buffer = buffer.replace(/\r\n/g, '\n')

      const events = buffer.split('\n\n')
      buffer = events.pop() || ''
      events.forEach(eventText => processSseEvent(eventText, handlers.onChunk))
    }

    if (buffer.trim()) {
      processSseEvent(buffer.replace(/\r\n/g, '\n'), handlers.onChunk)
    }
    handlers.onDone?.()
  } catch (error) {
    handlers.onError?.(error)
    throw error
  } finally {
    reader.releaseLock()
  }
}

function processSseEvent(eventText: string, onChunk: (chunk: string) => void): void {
  const lines = eventText.split('\n')
  let chunkData = ''

  lines.forEach(line => {
    if (!line.startsWith('data:')) return

    let dataStr = line.substring(5)
    if (dataStr.startsWith(' ')) {
      dataStr = dataStr.substring(1)
    }
    chunkData += dataStr.replace(/\\n/g, '\n')
  })

  if (chunkData.length > 0) {
    onChunk(chunkData)
  }
}

export function getAgentRuns(limit = 20): Promise<ApiResponse<AgentRun[]>> {
  return request({
    url: '/v1/agent-trace/runs',
    method: 'get',
    params: { limit }
  })
}

export function getAgentSteps(runId: string): Promise<ApiResponse<AgentStep[]>> {
  return request({
    url: `/v1/agent-trace/runs/${runId}/steps`,
    method: 'get'
  })
}

export function createGroup(data: {
  groupId: string
  groupName: string
  memberIds: string[]
}): Promise<ApiResponse<void>> {
  return request({
    url: '/v1/group/create',
    method: 'post',
    data
  })
}

export function getGroupMembers(groupId: string): Promise<ApiResponse<string[]>> {
  return request({
    url: `/v1/group/${groupId}/members`,
    method: 'get'
  })
}

export function addGroupMembers(data: {
  groupId: string
  memberIds: string[]
}): Promise<ApiResponse<void>> {
  return request({
    url: '/v1/group/members/add',
    method: 'post',
    data
  })
}

export function removeGroupMember(groupId: string, userId: string): Promise<ApiResponse<void>> {
  return request({
    url: `/v1/group/${groupId}/members/${userId}`,
    method: 'delete'
  })
}
