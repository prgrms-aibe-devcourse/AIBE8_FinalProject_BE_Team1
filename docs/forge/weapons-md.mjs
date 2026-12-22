// docs/forge/weapons.md를 디자인 시안(roster.js)에서 다시 뽑는다.
// 사용: node docs/forge/weapons-md.mjs <roster.js 경로> > docs/forge/weapons.md
//   예: node docs/forge/weapons-md.mjs ~/Developer/millennium-forge/src/main/resources/static/forge/design/roster.js > docs/forge/weapons.md
import { pathToFileURL } from 'node:url';

const rosterPath = process.argv[2];
if (!rosterPath) {
  console.error('roster.js 경로를 넘겨 주세요');
  process.exit(1);
}
const { WEAPONS, TYPES, RARITIES } = await import(pathToFileURL(rosterPath).href);
const LEVELS = ['+1~5', '+6~10', '+11~15', '+16~19', '+20'];
const out = [];

out.push('# 천년의 대장간 무기 구성 (v2 시안)', '');
out.push('> 이 표는 디자인 시안 `millennium-forge/src/main/resources/static/forge/design/roster.js`에서 그대로 뽑았다. 무기를 바꾸려면 시안 파일을 먼저 고치고 이 표를 다시 뽑는다 (`docs/forge/weapons-md.mjs`).');
out.push('> 서버 코드(`WeaponKind`)는 아직 v1(18종)이다. 서버를 이 구성에 맞추는 일은 [README](README.md)의 「서버와 v2 시안이 다른 점」을 본다.', '');
out.push('- 종류 ' + TYPES.length + '가지: ' + TYPES.map(([code, label]) => `${label} \`${code}\``).join(' · '));
out.push('- 희귀도: ' + Object.entries(RARITIES).map(([code, rarity]) => `${rarity.label} \`${code}\``).join(' · '));
out.push('- 모습은 5가지: ' + LEVELS.join(' · '));
out.push(`- 모두 ${WEAPONS.length}종`, '');

const rarities = Object.keys(RARITIES);
out.push('## 한눈에 보기', '');
out.push('| 종류 | ' + rarities.map((code) => RARITIES[code].label).join(' | ') + ' |');
out.push('| --- | ' + rarities.map(() => '---').join(' | ') + ' |');
for (const [type, label] of TYPES) {
  const cells = rarities.map(
    (rarity) =>
      WEAPONS.filter((w) => w.type === type && w.rarity === rarity)
        .map((w) => `${w.name} \`${w.code}\``)
        .join('<br>') || '-',
  );
  out.push(`| ${label} | ${cells.join(' | ')} |`);
}
out.push('');

for (const [type, label] of TYPES) {
  out.push(`## ${label} \`${type}\``, '');
  for (const w of WEAPONS.filter((weapon) => weapon.type === type)) {
    out.push(`### ${w.name} \`${w.code}\` · ${RARITIES[w.rarity].label}`, '');
    out.push(`${w.desc} (${w.concept})`, '');
    out.push('| 단계 | 이름 | 설명 |', '| --- | --- | --- |');
    w.forms.forEach((form, i) => out.push(`| ${LEVELS[i]} | ${form} | ${w.descs[i]} |`));
    out.push('');
  }
}
process.stdout.write(out.join('\n'));
