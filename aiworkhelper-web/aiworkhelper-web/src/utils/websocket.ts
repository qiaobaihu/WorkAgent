import type { WsMessage } from '@/types'

type MessageHandler = (message: WsMessage) => void
type ReconnectHandler = () => void

export class WebSocketClient {
  private ws: WebSocket | null = null
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null
  private heartbeatTimer: ReturnType<typeof setInterval> | null = null
  private reconnectAttempts = 0
  private maxReconnectAttempts = 5
  private messageHandlers: MessageHandler[] = []
  private reconnectHandlers: ReconnectHandler[] = []

  constructor(private readonly url: string, private readonly token: string) {}

  connect(): Promise<void> {
    return new Promise((resolve, reject) => {
      try {
        const wsUrl = `${this.url}?token=${encodeURIComponent(this.token)}`
        this.ws = new WebSocket(wsUrl)

        this.ws.onopen = () => {
          this.reconnectAttempts = 0
          this.startHeartbeat()
          resolve()
        }

        this.ws.onmessage = (event) => {
          try {
            const message: WsMessage = JSON.parse(event.data)
            this.ackReceivedMessage(message)
            this.messageHandlers.forEach(handler => handler(message))
          } catch (error) {
            console.error('解析 WebSocket 消息失败:', error)
          }
        }

        this.ws.onerror = (error) => {
          console.error('WebSocket 错误:', error)
          reject(error)
        }

        this.ws.onclose = () => {
          this.stopHeartbeat()
          this.attemptReconnect()
        }
      } catch (error) {
        reject(error)
      }
    })
  }

  send(message: WsMessage): string {
    const messageToSend = this.ensureMessageId(message)
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(JSON.stringify(messageToSend))
      return messageToSend.messageId || ''
    }
    console.error('WebSocket 未连接')
    return messageToSend.messageId || ''
  }

  sendAck(messageId: string): void {
    if (!messageId) return
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(JSON.stringify({
        messageId,
        messageType: 'ack',
        conversationId: '',
        recvId: '',
        sendId: '',
        chatType: 99,
        content: '',
        contentType: 1
      }))
    }
  }

  onMessage(handler: MessageHandler): void {
    if (!this.messageHandlers.includes(handler)) {
      this.messageHandlers.push(handler)
    }
  }

  offMessage(handler: MessageHandler): void {
    this.messageHandlers = this.messageHandlers.filter(item => item !== handler)
  }

  onReconnect(handler: ReconnectHandler): void {
    if (!this.reconnectHandlers.includes(handler)) {
      this.reconnectHandlers.push(handler)
    }
  }

  offReconnect(handler: ReconnectHandler): void {
    this.reconnectHandlers = this.reconnectHandlers.filter(item => item !== handler)
  }

  close(): void {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer)
      this.reconnectTimer = null
    }
    this.stopHeartbeat()
    if (this.ws) {
      this.ws.close()
      this.ws = null
    }
    this.messageHandlers = []
    this.reconnectHandlers = []
  }

  get readyState(): number {
    return this.ws?.readyState ?? WebSocket.CLOSED
  }

  get isConnected(): boolean {
    return this.ws?.readyState === WebSocket.OPEN
  }

  private ensureMessageId(message: WsMessage): WsMessage {
    if (message.messageType === 'ack' || message.chatType === 99) {
      return message
    }
    return {
      ...message,
      messageType: message.messageType || 'chat',
      messageId: message.messageId || this.createMessageId()
    }
  }

  private ackReceivedMessage(message: WsMessage): void {
    if (message.messageId && message.messageType !== 'ack' && message.chatType !== 99) {
      this.sendAck(message.messageId)
    }
  }

  private attemptReconnect(): void {
    if (this.reconnectAttempts >= this.maxReconnectAttempts) {
      console.error('WebSocket 重连失败，已达到最大重连次数')
      return
    }
    this.reconnectAttempts++
    this.reconnectTimer = setTimeout(() => {
      this.connect()
        .then(() => this.reconnectHandlers.forEach(handler => handler()))
        .catch(error => console.error('WebSocket 重连失败:', error))
    }, 3000 * this.reconnectAttempts)
  }

  private startHeartbeat(): void {
    this.heartbeatTimer = setInterval(() => {
      if (this.ws && this.ws.readyState === WebSocket.OPEN) {
        this.ws.send(JSON.stringify({
          messageType: 'ping',
          conversationId: '',
          recvId: '',
          sendId: '',
          chatType: 99,
          content: '',
          contentType: 1
        }))
      }
    }, 30000)
  }

  private stopHeartbeat(): void {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
  }

  private createMessageId(): string {
    if (crypto.randomUUID) {
      return crypto.randomUUID()
    }
    return `msg_${Date.now()}_${Math.random().toString(16).slice(2)}`
  }
}

export function createWebSocket(token: string): WebSocketClient {
  const wsUrl = import.meta.env.VITE_WS_BASE_URL || 'ws://127.0.0.1:9000'
  return new WebSocketClient(`${wsUrl}/ws`, token)
}
