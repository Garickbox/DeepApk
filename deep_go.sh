#!/bin/bash
# DeepApk: быстрый коммит+пуш из Termux (кнопка в приложении или вручную).
cd ~/DeepApk || exit 1
git add -A
if git diff --cached --quiet; then
  echo "Нет изменений для коммита"
else
  git commit -m "deep_go: $(date '+%Y-%m-%d %H:%M')"
fi
git push origin main
