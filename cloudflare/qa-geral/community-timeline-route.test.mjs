import test from 'node:test';
import assert from 'node:assert/strict';
import {withCommunityTimeline} from './community-timeline-route.mjs';

const env = {
  ATRIO_GENERAL_QA_MODE:'true',ATRIO_GENERAL_QA_PROJECT:'atrio-catolico-qa-geral',
  ATRIO_QA_BOOTSTRAP_ONLY:'true',PUSH_ENABLED:'false',BROADCAST_ENABLED:'false',
  GUARDIAO_ENABLED:'false',QA_MANUAL_ENABLED:'false',
};
const origin = 'https://atrio-qa-geral.atrio-catolico.workers.dev';
const path = '/v1/feed/community-timeline';
const request = (p,method='GET',host=origin) => new Request(host+p,{method});
test('preserves existing bootstrap routes and uses exact QA scope for timeline routes', async () => {
  const calls = [];
  const bootstrap = {other:'retained',async fetch(r,e,c){calls.push(['legacy',r,e,c]);return new Response('legacy');}};
  const discovery = {async fetch(r,e,c){calls.push(['timeline',r,e,c]);return new Response('timeline');}};
  const shared = withCommunityTimeline(bootstrap,discovery),ctx = {};
  assert.equal(shared.other,'retained');
  for (const [p,method] of [['/health','GET'],['/event','POST'],['/else','GET']]){
    const r=request(p,method);
    assert.equal(await (await shared.fetch(r,env,ctx)).text(),'legacy');
    assert.deepEqual(calls.at(-1),['legacy',r,env,ctx]);
  }
  for (const [e,r] of [
    [{...env,ATRIO_GENERAL_QA_PROJECT:'atrio-catolico'},request(path)],
    [{...env,ATRIO_GENERAL_QA_MODE:'false'},request(path)],
    [{...env,ATRIO_QA_BOOTSTRAP_ONLY:'false'},request(path)],
    [{...env,PUSH_ENABLED:'true'},request(path)],
    [{...env,FIREBASE_SERVICE_ACCOUNT_JSON:'synthetic'},request(path)],
    [env,request(path,'POST')],
    [env,request(path,'GET','https://preview.invalid')],
  ]) assert.equal((await shared.fetch(r,e,ctx)).status,404);
  assert.equal(calls.length,3);
  const r = request(path);
  assert.equal(await (await shared.fetch(r,env,ctx)).text(),'timeline');
  assert.deepEqual(calls.at(-1),['timeline',r,env,ctx]);
});
test('with missing timeline configuration, route never reads or writes data', async () => {
  const shared=withCommunityTimeline({async fetch(){throw Error('not a bootstrap route');}});
  assert.equal((await shared.fetch(request(path),env,{})).status,404);
});
