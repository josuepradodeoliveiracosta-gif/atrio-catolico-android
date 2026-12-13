// Public source only; never fetch Firebase, emit private source or approve deploy.
import {createHash} from 'node:crypto';
import {readFileSync} from 'node:fs';
import {renderClosedPilotRules,renderPilotShutdownRules} from '../firebase/qa-geral-celular/pilot/rules.mjs';
import {renderConversationPushPilotRules} from '../firebase/qa-geral-celular/pilot/conversation-push-rules.mjs';
import {renderParity} from '../firebase/qa-general/compose-parity-rules.mjs';
const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const known='74fbdc3589df5d028673ad7e263aa3ee94d5053a9349766b90cdbb66b5ed4568';
const catalog=[
 ['dedicated',()=>read('firebase/qa-geral-celular/firestore.rules')],
 ['root',()=>read('firestore.rules')],
 ['pilot_closed',renderClosedPilotRules],
 ['pilot_shutdown',renderPilotShutdownRules],
 ['pilot_push',renderConversationPushPilotRules],
 ['parity',()=>renderParity(read('firestore.rules'),read('firebase/atrio-conversas-v1.rules.fragment'),read('firebase/atrio-grupos-v1.rules.fragment'))]
];
let matches=[];
for(const [name,render] of catalog){
 try{
  const digest=createHash('sha256').update(render(),'utf8').digest('hex');
  console.log('RULES_CATALOG',name,digest);
  if(digest===known)matches.push(name);
 }catch{console.log('RULES_CATALOG_UNAVAILABLE',name);}
}
console.log('RULES_CATALOG_MATCH',matches.length?matches.join(','):'none');
console.log('NO_GO_DEPLOY; hash identity is not regression approval');
