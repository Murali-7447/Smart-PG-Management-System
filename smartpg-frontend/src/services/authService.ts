import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  AuthResponse,
  LoginRequest,
  RegisterRequest,
} from '../types/api';

export const authService = {
  async register(payload: RegisterRequest): Promise<AuthResponse> {
    const response = await httpClient.post<ApiResponse<AuthResponse>>(
      '/auth/register',
      payload
    );
    return response.data.data;
  },

  async login(payload: LoginRequest): Promise<AuthResponse> {
    const response = await httpClient.post<ApiResponse<AuthResponse>>(
      '/auth/login',
      payload
    );
    return response.data.data;
  },

  async getCurrentUser(): Promise<AuthResponse> {
    const response = await httpClient.get<ApiResponse<AuthResponse>>('/auth/me');
    return response.data.data;
  },
};
