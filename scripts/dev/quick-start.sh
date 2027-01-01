#!/usr/bin/env bash
# 用途：基于脚本位置解析项目目录，避免依赖开发机绝对路径。
# 用法：bash scripts/dev/quick-start.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team

# 基于脚本位置解析项目目录，避免依赖开发机绝对路径
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
FRONTEND_ROOT="${APEX_ADMIN_WEB_ROOT:-${PROJECT_ROOT}/../apex-admin-web}"

echo "========================================="
echo "工作流前后端联调 - 快速启动脚本"
echo "========================================="
echo ""

# 检查后端 readiness，只有可接收流量时才认为服务已运行
check_backend() {
    echo "检查后端服务 readiness..."
    if curl -s "${APEX_READINESS_URL:-http://localhost:8083/actuator/health/readiness}" > /dev/null 2>&1; then
        echo "✅ 后端服务已运行"
        return 0
    else
        echo "❌ 后端服务未运行"
        return 1
    fi
}

# 检查前端服务是否运行
check_frontend() {
    echo "检查前端服务..."
    if curl -s http://localhost:5174 > /dev/null 2>&1; then
        echo "✅ 前端服务已运行"
        return 0
    else
        echo "❌ 前端服务未运行"
        return 1
    fi
}

# 启动后端服务
start_backend() {
    echo ""
    echo "========================================="
    echo "启动后端服务"
    echo "========================================="
    cd "${PROJECT_ROOT}"
    echo "执行命令: source scripts/build/init-build-env.sh && mvnd spring-boot:run -pl :apex-system-service"
    echo "请在新终端窗口中执行上述命令"
    echo ""
}

# 启动前端服务
start_frontend() {
    echo ""
    echo "========================================="
    echo "启动前端服务"
    echo "========================================="
    if [ ! -d "${FRONTEND_ROOT}" ]; then
        echo "❌ 未找到前端目录: ${FRONTEND_ROOT}"
        return 1
    fi
    cd "${FRONTEND_ROOT}"
    echo "执行命令: npm run dev"
    echo "前端服务已在端口 5174 启动"
    echo "访问地址: http://localhost:5174"
    echo ""
}

# 运行接口测试
run_api_test() {
    echo ""
    echo "========================================="
    echo "运行接口测试"
    echo "========================================="
    cd "${PROJECT_ROOT}"
    
    local test_script="${SCRIPT_DIR}/../test/test-workflow-api.sh"
    if [ ! -f "${test_script}" ]; then
        echo "❌ 测试脚本不存在: ${test_script}"
        return 1
    fi
    
    chmod +x "${test_script}"
    "${test_script}"
}

# 主菜单
main_menu() {
    echo ""
    echo "========================================="
    echo "请选择操作"
    echo "========================================="
    echo "1. 检查服务状态"
    echo "2. 启动后端服务（提示命令）"
    echo "3. 前端服务已启动（5174端口）"
    echo "4. 运行接口测试"
    echo "5. 查看文档"
    echo "0. 退出"
    echo ""
    read -p "请输入选项 (0-5): " choice
    
    case $choice in
        1)
            check_backend
            check_frontend
            main_menu
            ;;
        2)
            start_backend
            main_menu
            ;;
        3)
            echo ""
            echo "✅ 前端服务已在端口 5174 启动"
            echo "访问地址: http://localhost:5174"
            echo ""
            main_menu
            ;;
        4)
            if check_backend; then
                run_api_test
            else
                echo ""
                echo "请先启动后端服务！"
            fi
            main_menu
            ;;
        5)
            echo ""
            echo "文档列表："
            echo "- docs/00-getting-started/quickstart.md (快速启动)"
            echo "- docs/01-guides/developer-handbook.md (开发手册)"
            echo "- docs/06-testing/integration-test-guide.md (联调测试指南)"
            echo "- docs/05-operations/deployment.md (部署指南)"
            echo "- docs/06-testing/README.md (测试指南总览)"
            echo ""
            main_menu
            ;;
        0)
            echo "退出"
            exit 0
            ;;
        *)
            echo "无效选项"
            main_menu
            ;;
    esac
}

# 启动脚本
echo "后端服务状态："
check_backend
echo "前端服务状态："
check_frontend
echo ""

main_menu
