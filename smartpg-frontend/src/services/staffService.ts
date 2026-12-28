import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  CreateWardenRequest,
  WardenResponse,
} from '../types/api';

export const staffService = {
  async getWardens(): Promise<WardenResponse[]> {
    const response = await httpClient.get<ApiResponse<WardenResponse[]>>(
      '/staff/wardens'
    );
    return response.data.data;
  },

  async createWarden(payload: CreateWardenRequest): Promise<WardenResponse> {
    const response = await httpClient.post<ApiResponse<WardenResponse>>(
      '/staff/wardens',
      payload
    );
    return response.data.data;
  },

  async toggleWardenStatus(wardenId: number): Promise<WardenResponse> {
    const response = await httpClient.patch<ApiResponse<WardenResponse>>(
      `/staff/wardens/${wardenId}/toggle-status`
    );
    return response.data.data;
  },
};
