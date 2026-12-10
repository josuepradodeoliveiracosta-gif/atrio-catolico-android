// Wrap the existing deployed QA bootstrap; never replace its routes or bindings.
import {createQaWorker} from '../../firebase/qa-general/feed-community-timeline-rest.mjs';

const route = '/v1/feed/community-timeline';
const origin = 'https://atrio-qa-geral.atrio-catolico.workers.dev';
const flag = (env, key, value) => env[key] === value;
const unavailable = () => Response.json({error:'not_found'},{
  status:404,headers:{'Cache-Control':'private, no-store'},
});

export function withCommunityTimeline(bootstrap, discovery = createQaWorker()) {
  if (typeof bootstrap?.fetch !== 'function') throw Error('qa_bootstrap_required');
  return {
    ...bootstrap,
    async fetch(request,env,ctx) {
      const url = new URL(request.url);
      if (url.pathname !== route) return bootstrap.fetch(request,env,ctx);
      // The older bootstrap D1 sentinel uses a different name from Firebase
      // QA General. It must not be changed to enable this separate read path.
      if (request.method !== 'GET' || url.origin !== origin ||
          !flag(env,'ATRIO_GENERAL_QA_MODE','true') ||
          !flag(env,'ATRIO_GENERAL_QA_PROJECT','atrio-catolico-qa-geral') ||
          !flag(env,'ATRIO_QA_BOOTSTRAP_ONLY','true') ||
          !['PUSH_ENABLED','BROADCAST_ENABLED','GUARDIAO_ENABLED','QA_MANUAL_ENABLED']
            .every(name => flag(env,name,'false')) ||
          env.FIREBASE_SERVICE_ACCOUNT_JSON || env.FIREBASE_WEB_API_KEY) return unavailable();
      return discovery.fetch(request,env,ctx);
    },
  };
}
