import { describe, expect, it } from 'vitest';
import { CheckoutResponse } from '../models/api.models';
import { buildPayHereForm } from './payhere-form';

const checkout: CheckoutResponse = {
  actionUrl: 'https://sandbox.payhere.lk/pay/checkout',
  method: 'POST',
  orderId: 'EVX-1',
  amount: '5000.00',
  currency: 'LKR',
  holdExpiresAt: '2026-12-01T10:00:00Z',
  fields: { merchant_id: '1234', order_id: 'EVX-1', hash: 'ABC' },
};

describe('buildPayHereForm', () => {
  it('creates a POST form with one hidden input per signed field', () => {
    const form = buildPayHereForm(checkout);
    expect(form.method).toBe('post');
    expect(form.action).toBe('https://sandbox.payhere.lk/pay/checkout');
    const inputs = Array.from(form.querySelectorAll('input'));
    expect(inputs.map((i) => [i.name, i.value])).toEqual([
      ['merchant_id', '1234'],
      ['order_id', 'EVX-1'],
      ['hash', 'ABC'],
    ]);
    expect(inputs.every((i) => i.type === 'hidden')).toBe(true);
    form.remove();
  });
});
