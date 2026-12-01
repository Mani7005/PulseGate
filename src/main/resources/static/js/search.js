// Search form: swap From/To, and stop searches where both are the same station.
document.querySelectorAll('[data-search]').forEach((form) => {
  const from = form.querySelector('[name="from"]');
  const to = form.querySelector('[name="to"]');
  const error = form.querySelector('[data-same-error]');

  form.querySelector('[data-swap]')?.addEventListener('click', () => {
    [from.value, to.value] = [to.value, from.value];
    error.hidden = true;
  });

  form.addEventListener('submit', (e) => {
    if (from.value && from.value === to.value) {
      e.preventDefault();
      error.hidden = false;
      to.focus();
    }
  });
});
