import request from '@/utils/request'
import { streamChat } from '@/api/chat'
import type { ApiResponse, ChatRequest, ChatResponse, UploadResponse } from '@/types'

export function uploadKnowledgeFile(file: File): Promise<ApiResponse<UploadResponse>> {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('chat', '1')

  return request({
    url: '/v1/upload/file',
    method: 'post',
    data: formData,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

export function knowledgeChat(data: ChatRequest): Promise<ApiResponse<ChatResponse>> {
  return request({
    url: '/v1/chat',
    method: 'post',
    data
  })
}

export const streamKnowledgeChat = streamChat
