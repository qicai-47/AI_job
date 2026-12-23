import os
import sys
from pathlib import Path

# 让直接从仓库根目录运行 pytest 时也能导入 ai.*。
CHATBOT_ROOT = Path(__file__).resolve().parents[1]
if str(CHATBOT_ROOT) not in sys.path:
    sys.path.insert(0, str(CHATBOT_ROOT))

# 仅用于本地单元测试的占位令牌；真实令牌只存在被 .gitignore 排除的 .env 中。
os.environ.setdefault("AI_SERVICE_TOKEN", "pytest-service-token-not-a-real-secret")
