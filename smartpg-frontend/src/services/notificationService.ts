import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  MyNotificationsResponse,
  NotificationResponse,
} from '../types/api';

export const notificationService = {
  async getMyNotifications(): Promise<MyNotificationsResponse> {
    const response = await httpClient.get<ApiResponse<MyNotificationsResponse>>(
      '/notifications/my'
    );
    return response.data.data;
  },

  async markNotificationRead(id: number): Promise<NotificationResponse> {
    const response = await httpClient.patch<ApiResponse<NotificationResponse>>(
      `/notifications/${id}/read`
    );
    return response.data.data;
  },

  async markAllNotificationsRead(): Promise<void> {
    await httpClient.patch<ApiResponse<void>>('/notifications/read-all');
  },
};
