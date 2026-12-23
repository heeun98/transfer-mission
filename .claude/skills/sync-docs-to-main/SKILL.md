---
name: sync-docs-to-main
description: 미션 문서(docs/송금미션/**)나 README.md의 개선 사항을 main 브랜치에 반영한다. 풀이 브랜치(heeun98)에서 문서를 고친 뒤 "main에도 반영해줘", "문서 동기화", "/sync-docs-to-main"이라고 하면 사용한다. 문서 개선만 골라 main 기반 브랜치에 체리픽하고 PR을 만들어 merge한다. 풀이 내용(docs/결정, 코드, 설정)은 절대 main으로 보내지 않는다.
---

# 미션 문서를 main에 동기화

풀이 브랜치에서 작업한 커밋 중 **문제지 개선에 해당하는 것만** main에 반영한다.
main은 보호돼 있어 직접 push가 안 되므로 반드시 브랜치 → PR → merge 절차를 쓴다.

## main에 보내도 되는 것 / 안 되는 것

| 보낸다 ✅ | 보내지 않는다 ❌ |
|---|---|
| `docs/송금미션/**` 의 설명·용어·예시 개선 | `docs/결정/**` (풀이 문서) |
| `README.md` 의 실행·안내 개선 | `transfer-server/**`, `fake-bank/**` (코드) |
| `scripts/**` 의 재현 스크립트 버그 수정 | `application.yaml` 등 설정 변경 |
| | `.claude/**` (이 스킬 자신 포함) |
| | 미션 문서의 "나의 결정" 채운 내용, "해결 결과" 섹션 |

의심스러우면 보내지 않는다. 문제지는 다른 참여자가 fork하는 원본이다.

## 절차

1. **대상 커밋 식별**: `git log origin/main..heeun98 --oneline -- docs/송금미션 README.md scripts` 로
   문서를 건드린 커밋을 찾고, `git show --stat <sha>` 로 각 커밋이 ❌ 목록의 경로를 함께
   건드리지 않는지 확인한다.
   - 문서만 건드린 커밋 → 그대로 체리픽 대상.
   - 문서와 풀이가 섞인 커밋 → 체리픽하지 말고 4번의 경로 한정 방식을 쓴다.
2. **브랜치 생성**: `git fetch origin main` 후 `git switch -c docs-sync-<주제> origin/main`.
   (이전 동기화 브랜치가 남아 있으면 이름이 겹치지 않게 한다)
3. **문서만 커밋**: 대상이 깨끗한 커밋들이면 `git cherry-pick <sha...>`.
4. **섞인 커밋이 있으면 경로 한정으로 가져온다**:
   `git checkout heeun98 -- docs/송금미션 README.md` 후 diff를 확인하고 커밋한다.
   이때 README의 풀이 관련 줄(docs/결정 안내 등)이 섞여 오면 그 부분은 되돌린다.
5. **내용 검수**: `git diff origin/main` 결과에 풀이 내용("나의 결정"이 채워진 것,
   "해결 결과", PENDING 같은 구현 언급)이 없는지 훑는다.
6. **PR 생성·merge**:
   `git push -u origin <브랜치>` →
   `gh pr create --base main --title "<문서 개선 요약>" --body "<변경 목록>"` →
   `gh pr merge <번호> --merge --delete-branch`.
7. **복귀**: `git switch heeun98`. heeun98은 이미 같은 내용을 갖고 있으므로 추가 동기화는 불필요하다.
   다음 턴을 위해 `git log --oneline origin/main -3` 으로 main 반영을 확인해 보고한다.

## 주의

- 이 스킬 파일(`.claude/**`)은 heeun98 전용이다. 어떤 경우에도 main으로 보내는 diff에
  포함시키지 않는다.
- PR 본문 끝에는 `🤖 Generated with [Claude Code](https://claude.com/claude-code)` 를 붙인다.
- merge 후 원격 브랜치는 `--delete-branch`로 지워 저장소를 깨끗하게 유지한다.
