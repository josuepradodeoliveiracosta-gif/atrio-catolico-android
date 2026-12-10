// Renderer offline. Nunca carrega credenciais nem publica regras.
import {readFileSync, writeFileSync} from 'node:fs';
import {resolve} from 'node:path';
import {fileURLToPath} from 'node:url';

export function renderCommunityTimelineRules(base, {pilotOnly = false} = {}) {
  if (typeof base !== 'string' || !base.startsWith("rules_version = '2';\nservice cloud.firestore {\n") ||
      base.includes('function communityTimelineEnabled()') || Buffer.byteLength(base) > 245000)
    throw Error('timeline_rules_baseline');
  let source = base;
  function swap(before, after) {
    if (source.split(before).length !== 2) throw Error('timeline_rules_anchor');
    source = source.replace(before, after);
  }
  const membership = pilotOnly ? `
    function communityTimelinePilotMember(uid) {
      let config = get(/databases/$(database)/documents/app_config/community_feed).data;
      let members = config.get('communityTimelinePilotMembers', []);
      let until = config.get('communityTimelinePilotUntil', request.time);
      return config.get('communityTimelineEnabled', false) == true
        && members is list && members.size() >= 2 && members.size() <= 4 && uid in members
        && until is timestamp && until > request.time && until <= request.time + duration.value(2, 'h');
    }
` : '';
  const pilotAuthor = pilotOnly ? ' && communityTimelinePilotMember(post.authorUid)' : '';
  const pilotViewer = pilotOnly ? ' && communityTimelinePilotMember(request.auth.uid)' : '';
  const policy = membership + `    function communityTimelineEnabled() {
      return get(/databases/$(database)/documents/app_config/community_feed).data
        .get('communityTimelineEnabled', false) == true;
    }
    function communityTimelinePost(post) {
      return post.destination == 'timeline' && post.format == 'post'
        && post.get('audience', '') == 'community';
    }
    function validTimelineAudience(post) {
      return !('audience' in post) || (communityTimelinePost(post) && communityTimelineEnabled()${pilotAuthor});
    }
    function canChangeTimelineAudience(before, after) {
      return before.published == true && before.destination == 'timeline' && before.format == 'post'
        && me(before.authorUid) && emailVerificationAllowsCommunityAccess()
        && after.diff(before).affectedKeys().hasOnly(['audience'])
        && (!('audience' in after)
          || (validTimelineAudience(after) && communityPublicationAllowed()));
    }
`;
  swap('    function feedPostReadable(post) {', policy + '    function feedPostReadable(post) {');
  swap('&& (feedFriendshipAccepted(post.authorUid, request.auth.uid)\n                  || feedFriendshipAccepted(request.auth.uid, post.authorUid))',
    `&& (feedFriendshipAccepted(post.authorUid, request.auth.uid)\n                  || feedFriendshipAccepted(request.auth.uid, post.authorUid)\n                  || (communityTimelinePost(post) && communityTimelineEnabled()${pilotAuthor}${pilotViewer}))`);
  swap("'authorUid', 'destination', 'format', 'title', 'body', 'published', 'hasImage', 'createdAt',",
    "'authorUid', 'destination', 'format', 'title', 'body', 'published', 'hasImage', 'createdAt', 'audience',");
  swap("&& post.format in ['post', 'question']\n        && (noFeedDepth(post)",
    "&& post.format in ['post', 'question']\n        && validTimelineAudience(post)\n        && (noFeedDepth(post)");
  swap('        || validFeedDepthChange(postId, resource.data, request.resource.data)\n      );',
    '        || validFeedDepthChange(postId, resource.data, request.resource.data)\n' +
    '        || canChangeTimelineAudience(resource.data, request.resource.data)\n      );');
  return source;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  if (process.argv.length !== 4 && !(process.argv.length === 5 && process.argv[4] === '--pilot-only')) throw Error('Indique base versionada e caminho novo para o candidato offline.');
  const [, , base, out] = process.argv;
  const dest = resolve(out);
  if (!dest.endsWith('.generated.rules')) throw Error('O resultado deve ser .generated.rules.');
  writeFileSync(dest, renderCommunityTimelineRules(readFileSync(base, 'utf8'), {pilotOnly:process.argv[4] === '--pilot-only'}), {flag:'wx', mode:0o600});
}
