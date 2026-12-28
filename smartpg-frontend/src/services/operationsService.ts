import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  ComplaintResponse,
  ComplaintStatus,
  CreateComplaintRequest,
  CreateNoticeRequest,
  NoticeResponse,
  UpdateComplaintStatusRequest,
} from '../types/api';

export const operationsService = {
  async createComplaint(
    payload: CreateComplaintRequest
  ): Promise<ComplaintResponse> {
    const response = await httpClient.post<ApiResponse<ComplaintResponse>>(
      '/operations/complaints',
      payload
    );
    return response.data.data;
  },

  async getComplaints(status?: ComplaintStatus): Promise<ComplaintResponse[]> {
    const response = await httpClient.get<ApiResponse<ComplaintResponse[]>>(
      '/operations/complaints',
      { params: status ? { status } : undefined }
    );
    return response.data.data;
  },

  async getMyComplaints(): Promise<ComplaintResponse[]> {
    const response = await httpClient.get<ApiResponse<ComplaintResponse[]>>(
      '/operations/complaints/my'
    );
    return response.data.data;
  },

  async updateComplaintStatus(
    complaintId: number,
    payload: UpdateComplaintStatusRequest
  ): Promise<ComplaintResponse> {
    const response = await httpClient.patch<ApiResponse<ComplaintResponse>>(
      `/operations/complaints/${complaintId}`,
      payload
    );
    return response.data.data;
  },

  async createNotice(payload: CreateNoticeRequest): Promise<NoticeResponse> {
    const response = await httpClient.post<ApiResponse<NoticeResponse>>(
      '/operations/notices',
      payload
    );
    return response.data.data;
  },

  async getNotices(): Promise<NoticeResponse[]> {
    const response = await httpClient.get<ApiResponse<NoticeResponse[]>>(
      '/operations/notices'
    );
    return response.data.data;
  },

  async archiveNotice(noticeId: number): Promise<void> {
    await httpClient.delete<ApiResponse<unknown>>(
      `/operations/notices/${noticeId}`
    );
  },
};
