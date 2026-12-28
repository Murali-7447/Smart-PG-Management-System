import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  CompleteExitSettlementRequest,
  ExitSettlementResponse,
  InitiateNoticeRequest,
  MarkRefundPaidRequest,
  UpcomingVacancyResponse,
} from '../types/api';

export const exitService = {
  async initiateNotice(
    payload: InitiateNoticeRequest
  ): Promise<UpcomingVacancyResponse> {
    const response = await httpClient.post<ApiResponse<UpcomingVacancyResponse>>(
      '/exits/notice',
      payload
    );
    return response.data.data;
  },

  async withdrawNotice(): Promise<void> {
    await httpClient.post<ApiResponse<void>>('/exits/notice/withdraw');
  },

  async getUpcomingVacancies(): Promise<UpcomingVacancyResponse[]> {
    const response = await httpClient.get<
      ApiResponse<UpcomingVacancyResponse[]>
    >('/exits/upcoming-vacancies');
    return response.data.data;
  },

  async previewSettlement(
    allocationId: number,
    params: {
      actualCheckOutDate: string;
      damageDeductions: number;
      waiveShortNoticePenalty: boolean;
    }
  ): Promise<ExitSettlementResponse> {
    const response = await httpClient.get<ApiResponse<ExitSettlementResponse>>(
      `/exits/${allocationId}/preview`,
      { params }
    );
    return response.data.data;
  },

  async completeSettlement(
    allocationId: number,
    payload: CompleteExitSettlementRequest
  ): Promise<ExitSettlementResponse> {
    const response = await httpClient.post<ApiResponse<ExitSettlementResponse>>(
      `/exits/${allocationId}/settle`,
      payload
    );
    return response.data.data;
  },

  async markRefunded(
    settlementId: number,
    payload: MarkRefundPaidRequest
  ): Promise<ExitSettlementResponse> {
    const response = await httpClient.patch<ApiResponse<ExitSettlementResponse>>(
      `/exits/${settlementId}/mark-refunded`,
      payload
    );
    return response.data.data;
  },

  async getMySettlement(): Promise<ExitSettlementResponse | null> {
    const response = await httpClient.get<
      ApiResponse<ExitSettlementResponse | null>
    >('/exits/my-settlement');
    return response.data.data;
  },
};
