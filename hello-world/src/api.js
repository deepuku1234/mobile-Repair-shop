/** Error from the Spring Boot API. `status` is the HTTP status code (401 = not signed in). */
export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

/** Calls the backend and returns the JSON body (null for 204). Throws ApiError on any failure. */
export async function api(url, options) {
  let res;
  try {
    res = await fetch(url, options);
  } catch {
    throw new ApiError('Cannot reach the server. Check your connection and try again.', 0);
  }
  if (!res.ok) {
    let message = res.status === 401 ? 'Session expired. Please sign in again.'
      : 'Something went wrong. Please try again.';
    try {
      message = (await res.json()).error || message;
    } catch {
      /* the body was not JSON */
    }
    throw new ApiError(message, res.status);
  }
  return res.status === 204 ? null : res.json();
}

/** Options for a request with a JSON body. */
export const send = (method, body) => ({
  method,
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(body),
});
