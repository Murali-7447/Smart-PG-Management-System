import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  BedAllocationRequest,
  KycStatus,
  TenantOnboardRequest,
  TenantResponse,
} from '../types/api';

export const tenantService = {
  async onboardTenant(payload: TenantOnboardRequest): Promise<TenantResponse> {
    const response = await httpClient.post<ApiResponse<TenantResponse>>(
      '/tenants/onboard',
      payload
    );
    return response.data.data;
  },

  async getAllTenants(): Promise<TenantResponse[]> {
    const response = await httpClient.get<ApiResponse<TenantResponse[]>>(
      '/tenants'
    );
    return response.data.data;
  },

  async getMyProfile(): Promise<TenantResponse> {
    const response = await httpClient.get<ApiResponse<TenantResponse>>(
      '/tenants/me'
    );
    return response.data.data;
  },

  async updateKycStatus(
    tenantId: number,
    status: KycStatus
  ): Promise<TenantResponse> {
    const response = await httpClient.patch<ApiResponse<TenantResponse>>(
      `/tenants/${tenantId}/kyc`,
      null,
      { params: { status } }
    );
    return response.data.data;
  },

  async allocateBed(payload: BedAllocationRequest): Promise<TenantResponse> {
    const response = await httpClient.post<ApiResponse<TenantResponse>>(
      '/allocations',
      payload
    );
    return response.data.data;
  },

  async vacateBed(
    allocationId: number,
    checkOutDate: string
  ): Promise<TenantResponse> {
    const response = await httpClient.post<ApiResponse<TenantResponse>>(
      `/allocations/${allocationId}/vacate`,
      null,
      { params: { checkOutDate } }
    );
    return response.data.data;
  },
};
