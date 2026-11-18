const $ = id => document.getElementById(id);
let access;
function status(text) { $('status').textContent = text; }
function signedOut(text) {
    access = undefined;
    $('signedIn').hidden = true;
    $('signedOut').hidden = false;
    for (const id of ['name','email','detail','scope']) $(id).textContent = '';
    status(text);
}
async function post(path) {
    const bootstrap = await fetch('/api/session/csrf', {cache:'no-store'});
    if (!bootstrap.ok) throw new Error('Session unavailable.');
    const csrf = await bootstrap.json();
    const response = await fetch(path, {method:'POST', headers:{[csrf.headerName]:csrf.token}});
    if (!response.ok) throw new Error('The session could not be updated.');
    return response.json();
}
async function resource(path, retry = true) {
    const response = await fetch(path,{headers:{Authorization:'Bearer ' + access},cache:'no-store'});
    if (response.status === 401 && retry) {
        access = (await post('/auth/refresh')).access_token;
        return resource(path,false);
    }
    if (!response.ok) throw new Error('Protected information is unavailable. Sign in again.');
    return response.json();
}
async function load() {
    status('Checking session...');
    const response = await fetch('/auth/token',{cache:'no-store'});
    if (response.status === 401) return signedOut(new URLSearchParams(location.search).has('denied') ? 'Access was declined.' : '');
    if (!response.ok) throw new Error('Session unavailable.');
    access = (await response.json()).access_token;
    const profile = await resource('/api/profile');
    const detail = await resource('/api/protected');
    $('name').textContent = profile.displayName;
    $('email').textContent = profile.email || '';
    $('detail').textContent = detail.message;
    $('scope').textContent = 'Permissions: ' + (profile.email ? 'profile, email' : 'profile');
    $('signedOut').hidden = true;
    $('signedIn').hidden = false;
    status('');
}
$('logout').onclick = async () => {
    $('logout').disabled = true;
    try {
        const result = await post('/auth/logout');
        signedOut(result.revoked ? 'Signed out locally. Your JSF Identity session is still active.' : 'Signed out locally. Central revocation could not be confirmed.');
    } catch { signedOut('Sign-out could not be confirmed. Retry when connected.'); }
    finally { $('logout').disabled = false; }
};
load().catch(error => signedOut(error.message));
