const fs = require('fs');
const source = fs.readFileSync('frontend/src/main/java/com/checkers/localization/AppText.java', 'utf8');

for (const code of ['es', 'ar', 'th', 'wo', 'yue']) {
    const marker = '"' + code + '", Map.ofEntries(';
    const start = source.indexOf(marker);
    if (start < 0) continue;

    const tail = source.slice(start);
    let depth = 1;
    let quoted = false;
    let escaped = false;
    let end = -1;

    for (let i = tail.indexOf('(') + 1; i < tail.length; i++) {
        const char = tail[i];
        if (quoted) {
            if (escaped) escaped = false;
            else if (char === '\\') escaped = true;
            else if (char === '"') quoted = false;
            continue;
        }
        if (char === '"') quoted = true;
        else if (char === '(') depth++;
        else if (char === ')') {
            depth--;
            if (depth === 0) {
                end = i;
                break;
            }
        }
    }

    const section = tail.slice(tail.indexOf('(') + 1, end);
    const counts = new Map();
    for (const match of section.matchAll(/Map\.entry\(\s*"((?:[^"\\]|\\.)*)"/g)) {
        const key = match[1];
        counts.set(key, (counts.get(key) || 0) + 1);
    }

    const duplicates = [...counts.entries()].filter(([key, count]) => count > 1);
    console.log(code + ': ' + JSON.stringify(duplicates));
}
