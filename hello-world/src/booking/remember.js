/**
 * Remembers a returning customer's name and phone number, and their last booking, on this device only
 * (nothing is sent anywhere). Storage can be unavailable (private browsing), so every call is safe to fail.
 */
const CUSTOMER = 'mrs.customer';
const LAST_BOOKING = 'mrs.lastBooking';

function read(key) {
  try {
    return JSON.parse(localStorage.getItem(key)) ?? {};
  } catch {
    return {};
  }
}

function write(key, value) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    /* storage is full or blocked: the page works the same without it */
  }
}

export const loadCustomer = () => read(CUSTOMER);
export const saveCustomer = customer => write(CUSTOMER, customer);

export function forgetCustomer() {
  try {
    localStorage.removeItem(CUSTOMER);
  } catch {
    /* nothing to forget */
  }
}

export const loadLastBooking = () => read(LAST_BOOKING);
export const saveLastBooking = booking => write(LAST_BOOKING, booking);

export function forgetLastBooking() {
  try {
    localStorage.removeItem(LAST_BOOKING);
  } catch {
    /* nothing to forget */
  }
}
