const dateRegex = /\d{8}/;

const seasonEpisodeTableLoader = new ElementLoader('tblEp', function () {
    return getLoaderUrl('table');
}, null);

const insertSeasonEpisodeLoader = new ElementLoader('divIns', function () {
    return getLoaderUrl('insert')
}, loadSeasonEpisodeData);

const updateLoader = new ElementLoader('divUpd', function () {
    const sid = document.getElementById('sid').value;
    const eid = document.getElementById('eid').value;

    const t1id = document.getElementById('t1id').value;
    const t2id = document.getElementById('t2id').value;
    const s1 = document.getElementById('s1').value;
    const s2 = document.getElementById('s2').value;
    const dt = document.getElementById('dt').value;
    const t1w = getValueFromCheckbox('t1w');
    const lr = getValueFromCheckbox('lr');

    if (doCheckAndAlert(checkNumericOrEmpty(s1), 'Invalid numeric value score 1') &&
        doCheckAndAlert(checkNumericOrEmpty(s2), 'Invalid numeric value score 2') &&
        doCheckAndAlert(checkDateOrEmpty(dt), 'Invalid date')) {
        let url = `/seasonepisode/update?sid=${sid}&eid=${eid}`;
        url = appendIfNonEmpty(url, 't1id', t1id);
        url = appendIfNonEmpty(url, 't2id', t2id);
        url = appendIfNonEmpty(url, 's1', s1);
        url = appendIfNonEmpty(url, 's2', s2);
        url = appendIfNonEmpty(url, 'dt', dt);
        url = `${url}&t1w=${t1w}&lr=${lr}`;

        return url;
    }

    return null;
}, null);

function loadSeasonEpisodeData() {
    seasonEpisodeTableLoader.loadElement();
}

function insertSeasonEpisodes() {
    insertSeasonEpisodeLoader.loadElement();
}

function goToManageSeasonEpisode(eid) {
    const sid = document.getElementById('inpSeasId').value;

    goToUrl('seasonepisode/manage', `sid=${sid}&eid=${eid}`);
}

function handleUpd() {
    setTeam1Win();
    updateLoader.loadElement();
}

function setTeam1Win() {
    const s1 = document.getElementById('s1').value;
    const s2 = document.getElementById('s2').value;
    const dt = document.getElementById('dt').value;

    if (checkNumeric(s1) && checkNumeric(s2) && checkDate(dt))
        document.getElementById('t1w').checked = parseInt(s1) > parseInt(s2);
}

function getLoaderUrl(specificPart) {
    const sid = document.getElementById('inpSeasId').value;

    return `/seasonepisode/${specificPart}?sid=${sid}`;
}

function checkNumeric(str) {
    return !isEmptyOrNull(str) && !isNaN(parseInt(str));
}

function checkNumericOrEmpty(str) {
    return isEmptyOrNull(str) || !isNaN(parseInt(str));
}

function checkDate(str) {
    return !isEmptyOrNull(str) && dateRegex.test(str);
}

function checkDateOrEmpty(str) {
    return isEmptyOrNull(str) || dateRegex.test(str);
}

function doCheckAndAlert(check, errorMessage) {
    if (!check)
        alert(errorMessage);

    return check;
}
