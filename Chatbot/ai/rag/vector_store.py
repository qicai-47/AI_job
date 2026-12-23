import os
import sys

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, AGENT_ROOT)

from langchain_chroma import Chroma
from langchain_text_splitters import RecursiveCharacterTextSplitter
from chromadb.config import Settings

from ai.handler.config_handler import chroma_config
from ai.handler.file_handler import get_file_md5_hex, check_file_md5_hex, save_file_md5_hex, pdf_loader, text_loader
from ai.handler.logger_handler import get_app_logger
from ai.model.factory import embedding_model

# 日志记录器
logger = get_app_logger("vector_store")


def _resolve_persist_directory() -> str:
    """将 chroma.yaml 中的相对路径按 Chatbot 根目录解析，避免受启动目录影响。"""
    path = chroma_config["persist_directory"]
    if os.path.isabs(path):
        return path
    return os.path.normpath(os.path.join(AGENT_ROOT, path))



# 向量存储服务
class VectorStoreService:
    def __init__(self):
        # 向量存储
        self.vector_store = Chroma(
            collection_name=chroma_config["collection_name"],
            embedding_function= embedding_model,
            persist_directory=_resolve_persist_directory(),
            client_settings=Settings(anonymized_telemetry=False),
        )
        # 文本分块
        self.spliter=RecursiveCharacterTextSplitter(
            chunk_size=chroma_config["chunk_size"],
            chunk_overlap=chroma_config["chunk_overlap"],
            separators=chroma_config["separators"],
            length_function=len
        )

    #获取检索器
    def get_retriever(self):
        search_kwargs = {"k": chroma_config.get("k", 3)}
        threshold = chroma_config.get("score_threshold")
        if threshold is not None:
            search_kwargs["score_threshold"] = threshold
            return self.vector_store.as_retriever(
                search_type="similarity_score_threshold",
                search_kwargs=search_kwargs,
            )
        return self.vector_store.as_retriever(search_kwargs=search_kwargs)

    #加载文档
    def load_document(self):
        """加载知识文档到向量库（MD5去重）"""
        from langchain_core.documents import Document
        
        data_path = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "data")
        md5_store_path = os.path.join(_resolve_persist_directory(), chroma_config["md5_hex_store"])
            
        # 遍历数据目录
        if not os.path.exists(data_path):
            raise FileNotFoundError(f"数据目录不存在：{data_path}")
            
        for filename in os.listdir(data_path):
            file_path = os.path.join(data_path, filename)
                
            # 跳过目录
            if os.path.isdir(file_path):
                continue
                
            # 检查文件类型
            ext = filename.lower().split(".")[-1]
            if ext not in chroma_config["allow_knowledge_file_type"]:
                continue
                
            # 计算 MD5 并检查是否已处理
            md5_hex = get_file_md5_hex(file_path)
            if check_file_md5_hex(md5_hex, md5_store_path):
                logger.info(f"跳过已处理文件：{filename}")
                continue
                
            try:
                # 加载文档内容
                if ext == "txt":
                    content = text_loader(file_path)
                elif ext == "pdf":
                    content = pdf_loader(file_path)
                else:
                    continue
                
                # 创建文档对象
                documents = [Document(page_content=content, metadata={"source": filename})]
                    
                # 分割文本
                texts = self.spliter.split_documents(documents)
                    
                # 添加到向量库
                if texts:
                    self.vector_store.add_documents(texts)
                    save_file_md5_hex(md5_hex, md5_store_path)
                    logger.info(f"成功加载：{filename}")
                        
            except Exception as e:
                logger.error(f"加载文件失败 {filename}: {e}")


if __name__ == "__main__":
    # 用法：在 Chatbot 目录下执行 python ai/rag/vector_store.py
    VectorStoreService().load_document()
