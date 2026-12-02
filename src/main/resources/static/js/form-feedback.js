(() => {
    const controlSelector = 'input:not([type=hidden]), select, textarea';
    const errors = new WeakMap();
    let nextErrorId = 0;

    function showField(control, message) {
        let note = errors.get(control);
        const focusable = focusTarget(control);
        if (!message) {
            if (!note) return;
            const descriptions = (focusable.getAttribute('aria-describedby') || '').split(/\s+/)
                .filter(id => id && id !== note.id);
            if (descriptions.length) focusable.setAttribute('aria-describedby', descriptions.join(' '));
            else focusable.removeAttribute('aria-describedby');
            focusable.removeAttribute('aria-invalid');
            note.remove();
            errors.delete(control);
            return;
        }
        if (!note) {
            note = document.createElement('span');
            note.className = 'form-field-error';
            note.id = 'form-field-error-' + ++nextErrorId;
            note.setAttribute('aria-live', 'polite');
            const anchor = control.tomselect?.wrapper || control.closest('.select-wrapper') || control;
            anchor.insertAdjacentElement('afterend', note);
            const description = focusable.getAttribute('aria-describedby');
            focusable.setAttribute('aria-describedby', description ? description + ' ' + note.id : note.id);
            errors.set(control, note);
        }
        if (note.textContent !== message) note.textContent = message;
        focusable.setAttribute('aria-invalid', 'true');
    }

    function visibleControl(control) {
        return control.tomselect?.wrapper || control.closest('.select-wrapper') || control;
    }

    function focusTarget(control) {
        return control.tomselect?.control_input || control.closest('.select-wrapper')?.querySelector('.select-dropdown') || control;
    }

    function validationMessage(control) {
        const visible = visibleControl(control);
        if (control.disabled || control.readOnly || !visible.getClientRects().length) return '';
        const value = control.value;
        const required = control.required || (control.dataset.requiredIf &&
            document.querySelector(control.dataset.requiredIf));
        if (required && (!value.trim() || (control.type === 'checkbox' && !control.checked))) {
            return 'Uzupełnij wymagane pole.';
        }
        const matches = control.dataset.matches && document.getElementById(control.dataset.matches);
        if (matches && value && value !== matches.value) return 'Hasła muszą być identyczne.';
        if (control.maxLength >= 0 && value.length > control.maxLength) {
            return 'Maksymalna liczba znaków to ' + control.maxLength + '.';
        }
        if (control.validity.badInput) return 'Podaj poprawną liczbę.';
        if (control.validity.typeMismatch && control.type === 'email') return 'Podaj poprawny adres e-mail.';
        if (control.validity.rangeUnderflow) return 'Minimalna wartość to ' + control.min + '.';
        if (control.validity.rangeOverflow) return 'Maksymalna wartość to ' + control.max + '.';
        if (control.validity.stepMismatch) {
            return control.step === '0.01' ? 'Podaj liczbę z maksymalnie dwoma miejscami po przecinku.'
                : 'Podaj wartość zgodną z wymaganym krokiem.';
        }
        return control.validationMessage || '';
    }

    function validate(controls, focus = true) {
        let firstInvalid;
        for (const control of controls) {
            if (!control) continue;
            const message = validationMessage(control);
            showField(control, message);
            if (message && !firstInvalid) firstInvalid = control;
        }
        if (firstInvalid && focus) focusTarget(firstInvalid).focus();
        return !firstInvalid;
    }

    function validateEvent(event) {
        const control = event.target;
        if (!control.matches?.(controlSelector)) return;
        const tomSelect = control.closest('.ts-wrapper')?.previousElementSibling;
        const field = tomSelect?.tomselect ? tomSelect : control;
        if (event.type !== 'input' || errors.has(field) || field.value) validate([field], false);
        const linked = [...document.querySelectorAll('[data-matches]')]
            .filter(other => other.dataset.matches === field.id && (other.value || errors.has(other)));
        validate(linked, false);
    }

    for (const event of ['input', 'change', 'focusout', 'invalid']) {
        document.addEventListener(event, validateEvent, true);
    }

    document.addEventListener('reset', event => {
        event.target.querySelectorAll(controlSelector).forEach(control => showField(control, ''));
    }, true);

    document.addEventListener('submit', event => {
        if (!validate(event.target.querySelectorAll(controlSelector))) {
            event.preventDefault();
            event.stopImmediatePropagation();
        }
    }, true);

    document.addEventListener('click', event => {
        const trigger = event.target.closest('[data-validate]');
        if (!trigger) return;
        const controls = [...document.querySelectorAll(trigger.dataset.validate)];
        if (!validate(controls)) {
            event.preventDefault();
            event.stopImmediatePropagation();
        }
    }, true);

    function alertUser(message, origin = null) {
        let alert = document.getElementById('endpoint-error-alert');
        // A modal dialog sits above the document. Attach the message to that dialog while it is open.
        const dialog = origin?.closest('dialog[open]');
        (dialog || document.body).append(alert || (alert = document.createElement('div')));
        alert.id = 'endpoint-error-alert';
        alert.className = 'endpoint-error-alert';
        alert.setAttribute('role', 'alert');
        const text = document.createElement('span');
        text.textContent = message;
        const close = document.createElement('button');
        close.type = 'button';
        close.setAttribute('aria-label', 'Zamknij komunikat o błędzie');
        close.textContent = '×';
        close.addEventListener('click', () => alert.remove());
        alert.replaceChildren(text, close);
    }

    function findField(key, scope, route) {
        const match = /^\[(\d+)\]\.(.+)$/.exec(key);
        if (match && route === '/api/v1/phones') {
            const block = document.querySelectorAll('#scanResultsContainer .scan-item')[Number(match[1])];
            return block?.querySelector('[data-field="' + CSS.escape(match[2]) + '"]');
        }
        const name = CSS.escape(key);
        const selector = '[data-api-field="' + name + '"], [name="' + name + '"], #' + name;
        const fields = [...scope.querySelectorAll(selector)];
        return fields.find(control => control.matches(controlSelector) && !control.disabled &&
            visibleControl(control).getClientRects().length &&
            (!control.dataset.apiRoute || route.startsWith(control.dataset.apiRoute)));
    }

    function showResponseError(response, body, origin, route) {
        const fields = Object.entries(body.fieldErrors || {});
        const scope = origin?.closest('dialog, .modal, form') || document;
        const errors = fields.map(([key, message]) => {
            const field = findField(key, scope, route) || findField(key, document, route);
            if (field) showField(field, message);
            const label = field?.labels?.[0]?.textContent?.trim();
            return (label || (key === '_form' ? '' : key)) + (label || key !== '_form' ? ': ' : '') + message;
        });
        const fallback = response.status === 401 ? 'Zaloguj się ponownie, aby wykonać operację.'
            : 'Operacja nie powiodła się (HTTP ' + response.status + ').';
        const id = body.errorId || response.headers.get('X-Error-Id');
        alertUser([body.message || fallback, ...errors, id && 'Identyfikator błędu: ' + id].filter(Boolean).join('\n'), origin);
    }

    const fetchOriginal = window.fetch.bind(window);
    window.fetch = async (input, options) => {
        const url = new URL(input instanceof Request ? input.url : input, location.href);
        const isApi = url.origin === location.origin && (url.pathname.startsWith('/api/') || url.pathname === '/login');
        const origin = document.activeElement;
        let response;
        try {
            response = await fetchOriginal(input, options);
        } catch (error) {
            if (isApi && error.name !== 'AbortError') alertUser('Brak połączenia z serwerem. Sprawdź połączenie i spróbuj ponownie.', origin);
            throw error;
        }
        if (isApi && !response.ok) {
            const json = response.headers.get('content-type')?.includes('json');
            const body = json ? await response.clone().json().catch(() => ({})) : {};
            showResponseError(response, body || {}, origin, url.pathname);
        }
        return response;
    };

    window.FormFeedback = { validate, showField, alert: alertUser };
})();
