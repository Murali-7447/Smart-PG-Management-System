import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  DateRangeOptOutRequest,
  DateRangeOptOutResponse,
  KitchenHeadcountResponse,
  MessMenuResponse,
  MessRebateSummaryResponse,
  TenantMealStatusResponse,
  ToggleMealOptOutRequest,
  UpsertMessMenuRequest,
} from '../types/api';

export const messService = {
  async getWeeklyMenu(propertyId?: number): Promise<MessMenuResponse[]> {
    const response = await httpClient.get<ApiResponse<MessMenuResponse[]>>(
      '/mess/menu',
      { params: propertyId ? { propertyId } : undefined }
    );
    return response.data.data;
  },

  async upsertMenuItem(
    payload: UpsertMessMenuRequest
  ): Promise<MessMenuResponse> {
    const response = await httpClient.put<ApiResponse<MessMenuResponse>>(
      '/mess/menu',
      payload
    );
    return response.data.data;
  },

  async seedDefaultWeeklyMenu(
    propertyId: number
  ): Promise<MessMenuResponse[]> {
    const response = await httpClient.post<ApiResponse<MessMenuResponse[]>>(
      `/mess/menu/seed-default/${propertyId}`
    );
    return response.data.data;
  },

  async getMyDailyMeals(date?: string): Promise<TenantMealStatusResponse[]> {
    const response = await httpClient.get<
      ApiResponse<TenantMealStatusResponse[]>
    >('/mess/my-meals', { params: date ? { date } : undefined });
    return response.data.data;
  },

  async toggleMealOptOut(
    payload: ToggleMealOptOutRequest
  ): Promise<TenantMealStatusResponse> {
    const response = await httpClient.post<
      ApiResponse<TenantMealStatusResponse>
    >('/mess/opt-out', payload);
    return response.data.data;
  },

  async skipDateRange(
    payload: DateRangeOptOutRequest
  ): Promise<DateRangeOptOutResponse> {
    const response = await httpClient.post<
      ApiResponse<DateRangeOptOutResponse>
    >('/mess/opt-out/range', payload);
    return response.data.data;
  },

  async getMyRebateSummary(
    month?: string
  ): Promise<MessRebateSummaryResponse> {
    const response = await httpClient.get<
      ApiResponse<MessRebateSummaryResponse>
    >('/mess/my-rebate-summary', { params: month ? { month } : undefined });
    return response.data.data;
  },

  async getKitchenHeadcount(
    propertyId: number,
    date?: string
  ): Promise<KitchenHeadcountResponse> {
    const response = await httpClient.get<
      ApiResponse<KitchenHeadcountResponse>
    >('/mess/headcount', {
      params: date ? { propertyId, date } : { propertyId },
    });
    return response.data.data;
  },
};
