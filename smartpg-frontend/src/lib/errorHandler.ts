import axios from 'axios';
import type { ApiResponse } from '../types/api';

/**
 * Extracts a clean, user-friendly error message from an Axios/Spring Boot error.
 */
export function extractApiErrorMessage(
  error: unknown,
  fallbackMessage = 'An unexpected error occurred. Please try again.'
): string {
  if (axios.isAxiosError(error)) {
    const responseData = error.response?.data as
      | Partial<ApiResponse<unknown>>
      | undefined;

    if (responseData?.errors && typeof responseData.errors === 'object') {
      const fieldMessages = Object.entries(responseData.errors)
        .map(([field, msg]) => `${field}: ${msg}`)
        .join(' | ');
      if (fieldMessages.length > 0) {
        return fieldMessages;
      }
    }

    if (responseData?.message && responseData.message.trim().length > 0) {
      return responseData.message;
    }

    if (error.response?.status === 403) {
      return 'You do not have permission to perform this action.';
    }

    if (error.response?.status === 404) {
      return 'Requested resource was not found.';
    }

    if (error.code === 'ERR_NETWORK') {
      return 'Unable to connect to server. Please ensure the backend is running on port 8080.';
    }

    if (error.message) {
      return error.message;
    }
  }

  if (error instanceof Error && error.message) {
    return error.message;
  }

  return fallbackMessage;
}
