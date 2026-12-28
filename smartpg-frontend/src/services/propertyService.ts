import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  BedResponse,
  BedStatus,
  PropertyRequest,
  PropertyResponse,
  RoomRequest,
  RoomResponse,
} from '../types/api';

export const propertyService = {
  async getProperties(): Promise<PropertyResponse[]> {
    const response = await httpClient.get<ApiResponse<PropertyResponse[]>>(
      '/properties'
    );
    return response.data.data;
  },

  async createProperty(payload: PropertyRequest): Promise<PropertyResponse> {
    const response = await httpClient.post<ApiResponse<PropertyResponse>>(
      '/properties',
      payload
    );
    return response.data.data;
  },

  async getPropertyRooms(propertyId: number): Promise<RoomResponse[]> {
    const response = await httpClient.get<ApiResponse<RoomResponse[]>>(
      `/properties/${propertyId}/rooms`
    );
    return response.data.data;
  },

  async createRoom(
    propertyId: number,
    payload: RoomRequest
  ): Promise<RoomResponse> {
    const response = await httpClient.post<ApiResponse<RoomResponse>>(
      `/properties/${propertyId}/rooms`,
      payload
    );
    return response.data.data;
  },

  async updateBedStatus(
    bedId: number,
    status: Extract<BedStatus, 'AVAILABLE' | 'RESERVED' | 'MAINTENANCE'>
  ): Promise<BedResponse> {
    const response = await httpClient.patch<ApiResponse<BedResponse>>(
      `/beds/${bedId}/status`,
      null,
      { params: { status } }
    );
    return response.data.data;
  },
};
