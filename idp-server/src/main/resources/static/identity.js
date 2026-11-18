const byId = id => document.getElementById(id);
const page = document.body.dataset.page;
const params = new URLSearchParams(location.search);
const requestId = params.get('request_id');
const continuation = requestId && /^[a-f0-9-]{36}$/.test(requestId) ? '?request_id=' + encodeURIComponent(requestId) : '';
let csrf;
function message(text, error = false) {
    const box = byId('message');
    box.textContent = text;
    box.classList.toggle('error', error);
    box.setAttribute('role', error ? 'alert' : 'status');
    if (error) box.focus();
}
async function api(url, method = 'GET', body) {
    const headers = {};
    if (method !== 'GET') {
        csrf = await api('/api/session/csrf');
        headers[csrf.headerName] = csrf.token;
        if (body) headers['Content-Type'] = 'application/json';
    }
    const response = await fetch(url, {method, headers, body: body ? JSON.stringify(body) : undefined, cache:'no-store'});
    const data = await response.json().catch(() => null);
    if (!response.ok) {
        if (response.status === 401 && page === 'developer') location.replace('/login.html');
        throw new Error(data?.message || (page === 'consent' ? 'This request is unavailable. Restart sign-in from the application.' : 'Request failed. Check your session and try again.'));
    }
    return data;
}
async function run(button, action) {
    if (button?.disabled) return;
    if (button) button.disabled = true;
    try { await action(); } catch (error) { message(error.message || 'Connection failed. Try again.', true); }
    finally { if (button) button.disabled = false; }
}
if (page === 'login' || page === 'register') {
    byId('switch').href += continuation;
    if (params.has('created')) message('Account created. Sign in to continue.');
    byId('show').onclick = () => {
        const field = byId('password');
        field.type = field.type === 'password' ? 'text' : 'password';
        byId('show').textContent = field.type === 'text' ? 'Hide' : 'Show';
    };
    byId('account').onsubmit = event => {
        event.preventDefault();
        run(event.submitter, async () => {
            const data = Object.fromEntries(new FormData(event.target));
            message(page === 'login' ? 'Signing in...' : 'Creating account...');
            try { await api('/auth/' + page, 'POST', data); }
            finally { byId('password').value = ''; }
            if (page === 'register') location.assign('/login.html' + continuation + (continuation ? '&' : '?') + 'created=1');
            else location.assign(continuation ? '/consent.html' + continuation : '/developer');
        });
    };
}
if (page === 'consent') run(null, async () => {
    const [info, user, token] = await Promise.all([api('/oauth2/consent' + continuation), api('/auth/session'), api('/api/session/csrf')]);
    byId('request').textContent = info.clientName + ' is requesting permission to access your account.';
    byId('accountName').textContent = 'Signed in as ' + user.email;
    const labels = {profile: 'Profile - read your display name and account identifier.', email: 'Email - read your email address.'};
    for (const scope of info.scopes) {
        const li = document.createElement('li');
        li.textContent = labels[scope];
        byId('permissions').append(li);
    }
    const form = byId('consent');
    form.elements.request_id.value = info.requestId;
    const hidden = document.createElement('input');
    hidden.type = 'hidden';
    hidden.name = '_csrf';
    hidden.value = token.token;
    form.append(hidden);
    for (const button of form.querySelectorAll('button')) button.disabled = false;
    let submitted = false;
    form.onsubmit = event => {
        if (submitted) event.preventDefault();
        submitted = true;
        message('Returning to the application...');
    };
});
if (page === 'developer') {
    let editing, pageNumber = 0;
    const dialog = byId('secretDialog');
    function credentials(result) {
        byId('clientId').value = result.client.clientId;
        byId('secret').value = result.secret;
        dialog.showModal();
    }
    dialog.onclose = () => { byId('secret').value = ''; byId('clientId').value = ''; };
    byId('close').onclick = () => dialog.close();
    byId('copy').onclick = () => run(null, () => navigator.clipboard.writeText(byId('secret').value));
    byId('copyId').onclick = () => run(null, () => navigator.clipboard.writeText(byId('clientId').value));
    function edit(client) {
        editing = client;
        byId('name').value = client?.name || '';
        byId('uris').value = client?.redirectUris.join('\n') || '';
        byId('scopes').value = client?.scopes.includes('email') ? 'profile email' : 'profile';
        byId('save').textContent = byId('formTitle').textContent = client ? 'Save changes' : 'Register application';
        byId('cancel').hidden = !client;
        byId('name').focus();
    }
    function button(label, handler) {
        const node = document.createElement('button');
        node.className = 'secondary';
        node.textContent = label;
        node.onclick = () => run(node, handler);
        return node;
    }
    async function list() {
        const clients = await api('/developer/clients?page=' + pageNumber);
        const root = byId('clients');
        root.replaceChildren();
        if (!clients.length) root.textContent = 'No applications on this page.';
        byId('prev').hidden = pageNumber === 0;
        byId('next').hidden = clients.length < 25;
        for (const client of clients) {
            const card = document.createElement('article');
            const title = document.createElement('h3'), id = document.createElement('code'), status = document.createElement('p');
            title.textContent = client.name;
            id.textContent = client.clientId;
            status.textContent = client.status + ' · ' + client.scopes.join(', ');
            const actions = document.createElement('div');
            actions.className = 'actions';
            const url = '/developer/clients/' + encodeURIComponent(client.clientId);
            if (client.status === 'ACTIVE') actions.append(button('Edit', () => edit(client)),
                button('Rotate secret', async () => {
                    if (confirm('Rotate this secret? The previous secret will stop working.')) {
                        credentials(await api(url + '/rotate-secret', 'POST')); await list();
                    }
                }), button('Disable', async () => {
                    if (confirm('Disable this application and revoke its grants?')) { await api(url, 'DELETE'); await list(); }
                }));
            card.append(title, id, status, actions);
            root.append(card);
        }
    }
    byId('prev').onclick = () => run(byId('prev'), async () => { pageNumber--; await list(); });
    byId('next').onclick = () => run(byId('next'), async () => { pageNumber++; await list(); });
    byId('cancel').onclick = () => edit(null);
    byId('registry').onsubmit = event => {
        event.preventDefault();
        run(event.submitter, async () => {
            const data = {name:byId('name').value, redirectUris:byId('uris').value.trim().split(/\r?\n/).map(s=>s.trim()),
                scopes:byId('scopes').value.split(' '), version:editing?.version};
            if (editing) await api('/developer/clients/' + editing.clientId, 'PUT', data);
            else credentials(await api('/developer/clients', 'POST', data));
            edit(null); await list(); message('Application saved.');
        });
    };
    byId('logout').onclick = () => run(byId('logout'), async () => { await api('/auth/logout','POST'); location.replace('/login.html'); });
    run(null, async () => { const user = await api('/auth/session'); byId('owner').textContent = 'Signed in as ' + user.email; await list(); });
}
