// Preflight somente leitura. Executar a versão do verificador do SHA confiável,
// nunca a versão fornecida pela candidata. Não avalia mérito nem autoriza promoção.
import {execFileSync} from 'node:child_process';
import {pathToFileURL} from 'node:url';
const sha = s => typeof s === 'string' && /^[0-9a-f]{40}$/.test(s);
const targets = new Set(['docs/organizacao/SKILLS-ATRIO.md', ...['maestro','engenharia','seguranca','infraestrutura','qualidade','design','conhecimento'].map(n => ".agents/skills/atrio-"+n+"/SKILL.md")]);
const git = (...args) => execFileSync('git', args, {encoding:'utf8', maxBuffer: 2*1024*1024, timeout:10000}).trimEnd();
export function check(base, head) {
  if (!sha(base) || !sha(head) || base === head) throw Error('SHAs distintos e completos exigidos');
  for (const s of [base,head]) if (git('rev-parse','--verify',s+'^{commit}') !== s) throw Error('commit inválido');
  if (git('rev-parse',head+'^') !== base || git('rev-list','--parents','-n','1',head).split(' ').length !== 2) throw Error('candidata deve ser um commit de pai único na base atual');
  const entries = git('diff','--no-renames','--name-status','-z',base,head).split('\0').filter(Boolean);
  if (entries.length !== 2 || entries[0] !== 'M' || !targets.has(entries[1])) throw Error('escopo: alterar exatamente um manifesto existente ou catálogo');
  const path = entries[1];
  for (const s of [base,head]) if (!git('ls-tree',s,'--',path).startsWith('100644 blob ')) throw Error('arquivo regular não executável exigido');
  const size = Number(git('cat-file','-s',head+':'+path));
  if (!Number.isSafeInteger(size) || size < 1 || size > 16384) throw Error('tamanho fora do limite');
  const stats = git('diff','--no-renames','--numstat',base,head,'--',path).split('\t');
  if (stats.length !== 3 || !/^\d+$/.test(stats[0]) || !/^\d+$/.test(stats[1]) || Number(stats[0])+Number(stats[1]) > 40) throw Error('diff binário ou acima de 40 linhas');
  const body = git('show',head+':'+path);
  if (/[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]/.test(body) || body.includes('\uFFFD')) throw Error('texto inválido');
  return {status:'scope_pass',base,head,target:path,promotion_authorized:false};
}
if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try { if (process.argv.length !== 4) throw Error('uso: node candidate-scope.mjs BASE HEAD'); console.log(JSON.stringify(check(process.argv[2],process.argv[3]))); }
  catch(e) { console.error(JSON.stringify({status:'blocked',reason:String(e.message),promotion_authorized:false})); process.exitCode=1; }
}
