import { CheckoutResponse } from '../models/api.models';

/** Builds a hidden HTML form holding the signed PayHere fields our backend returned. */
export function buildPayHereForm(checkout: CheckoutResponse, doc: Document = document): HTMLFormElement {
  const form = doc.createElement('form');
  form.method = checkout.method.toUpperCase() === 'GET' ? 'get' : 'post';
  form.action = checkout.actionUrl;
  form.style.display = 'none';

  for (const [name, value] of Object.entries(checkout.fields)) {
    const input = doc.createElement('input');
    input.type = 'hidden';
    input.name = name;
    input.value = value;
    form.appendChild(input);
  }
  doc.body.appendChild(form);
  return form;
}

/** Sends the browser to PayHere. PayHere requires a real form POST; an XHR/fetch call would not work. */
export function submitPayHereForm(checkout: CheckoutResponse): void {
  buildPayHereForm(checkout).submit();
}
