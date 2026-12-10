// Renderer offline. Nunca carrega credenciais nem publica regras.
import {readFileSync, writeFileSync} from 'node:fs';
import {resolve} from 'node:path';
import {fileURLToPath} from 'node:url';

export function renderCommunityTimelineRules(base) {
  if (typeof base !== 'string' || !base.startsWith("rules_version = '2';\nservice cloud.firestore {\n") ||
      base.includes('function communityTimelineEnabled()') || Buffer.byteLength(base) > 245000)
    throw Error('timeline_rules_baseline');
  let source = base;
  function swap(before, after) {
    if (source.split(before).length !== 2) throw Error('timeline_rules_anchor');
    source = source.replace(before, after);
  }
  const policy = `    function communityTimelineEnabled() {
      return get(/databases/$(database)/documents/app_config/community_feed).data
        .get('communityTimelineEnabled', false) == true;
    }
    function communityTimelinePost(post) {
      return post.destination == 'timeline' && post.format == 'post'
        && post.get('audience', '') == 'community';
    }
    function validTimelineAudience(post) {
      return !('audience' in post) || (communityTimelinePost(post) && communityTimelineEnabled());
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
    '&& (feedFriendshipAccepted(post.authorUid, request.auth.uid)\n                  || feedFriendshipAccepted(request.auth.uid, post.authorUid)\n                  || (communityTimelinePost(post) && communityTimelineEnabled()))');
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
  if (process.argv.length !== 4) throw Error('Indique base versionada e caminho novo para o candidato offline.');
  const [, , base, out] = process.argv;
  const dest = resolve(out);
  if (!dest.endsWith('.generated.rules')) throw Error('O resultado deve ser .generated.rules.');
  writeFileSync(dest, renderCommunityTimelineRules(readFileSync(base, 'utf8')), {flag:'wx', mode:0o600});
}
