import type { RoomCalendarType } from '@/types/gad/meeting/room'

export type { RoomCalendarType }
export {
  ROOM_CALENDAR_TYPE_OPTIONS,
  roomCalendarTypeLabel,
  roomCalendarTypeTagType
} from '@/types/gad/meeting/room'

export interface RoomCalendarQuery {
  pageNum: number
  pageSize: number
  roomId?: string
  calendarType?: string
  dateFrom?: string
  dateTo?: string
}

export interface RoomCalendarVO {
  id: string
  roomId?: string | null
  calendarDate?: string | null
  calendarType?: string | null
  startTime?: string | null
  endTime?: string | null
  reason?: string | null
  createdBy?: string | null
  createdAt?: string | null
}

export interface RoomCalendarUpsertPayload {
  roomId: string
  calendarDate: string
  calendarType: RoomCalendarType
  startTime?: string | null
  endTime?: string | null
  reason?: string | null
}
