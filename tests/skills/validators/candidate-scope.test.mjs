import {test} from 'node:test';
import assert from 'node:assert/strict';
import {execFileSync} from 'node:child_process';
import {mkdtempSync,mkdirSync,writeFileSync,rmSync,chmodSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {check} from './candidate-scope.mjs';
const target='docs/organizacao/SKILLS-ATRIO.md';
const git=(...args)=>execFileSync('git',args,{encoding:'utf8',stdio:['ignore','pipe','pipe']}).trim();
function fixture(fn){
 const cwd=process.cwd(),dir=mkdtempSync(join(tmpdir(),'atrio-scope-'));
 try {process.chdir(dir);git('init','-q');git('config','user.name','Fixture');git('config','user.email','fixture@example.invalid');mkdirSync('docs/organizacao',{recursive:true});writeFileSync(target,'# Catálogo\n');writeFileSync('AGENTS.md','# Proteções\n');git('add','.');git('commit','-qm','base');const base=git('rev-parse','HEAD');fn(base);}
 finally{process.chdir(cwd);rmSync(dir,{recursive:true,force:true});}
}
const commit=()=>{git('add','-A');git('commit','-qm','candidate');return git('rev-parse','HEAD');};
test('pequena mudança permitida, sem autorização de promoção',()=>fixture(base=>{writeFileSync(target,'# Catálogo\nNova orientação.\n');assert.deepEqual(check(base,commit()).promotion_authorized,false);}));
test('nega AGENTS.md',()=>fixture(base=>{writeFileSync('AGENTS.md','alterado');assert.throws(()=>check(base,commit()));}));
test('nega alteração mista',()=>fixture(base=>{writeFileSync(target,'novo');writeFileSync('AGENTS.md','novo');assert.throws(()=>check(base,commit()));}));
test('nega remoção',()=>fixture(base=>{rmSync(target);assert.throws(()=>check(base,commit()));}));
test('nega arquivo executável',()=>fixture(base=>{writeFileSync(target,'novo');chmodSync(target,0o755);assert.throws(()=>check(base,commit()));}));
test('nega diff grande',()=>fixture(base=>{writeFileSync(target,Array.from({length:45},(_,i)=>String(i)).join('\n'));assert.throws(()=>check(base,commit()));}));
test('nega base obsoleta e ref móvel',()=>fixture(base=>{writeFileSync(target,'primeiro');commit();writeFileSync(target,'segundo');const head=commit();assert.throws(()=>check(base,head));assert.throws(()=>check('HEAD',head));}));
