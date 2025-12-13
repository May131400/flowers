// 订单管理页面JavaScript
let autoRefreshInterval = null;
document.addEventListener('DOMContentLoaded', function () {
    // 初始化变量
    let currentPage = 1;
    const pageSize = 8; // 每页8条数据
    let totalPages = 0;
    let totalRecords = 0;
    let currentFilters = {
        status: '',
        keyword: '',
        startDate: '',
        endDate: '',
        timeRange: 'week' // 默认显示一周的数据
    };

    let orderStatusWebSocket = null;
    let orderStatusUpdateCallbacks = new Map();


    // 全局变量
    let currentOrderId = null;
    let currentOrderNumber = '';
    let autoRefreshInterval = null;

    // 合并的状态映射（包含支付状态）
    const combinedStatusMap = {
        'pending': {
            text: '待支付',
            class: 'status-badge status-unpaid',
            icon: 'far fa-clock',
            canCancel: true,
            canShip: false,
            canReceive: false,
            canDelete: false
        },
        'paid': {
            text: '已支付',
            class: 'status-badge status-paid',
            icon: 'far fa-credit-card',
            canCancel: true,
            canShip: true,
            canReceive: false,
            canDelete: false
        },
        'shipped': {
            text: '已发货',
            class: 'status-badge status-shipped',
            icon: 'fas fa-shipping-fast',
            canCancel: false,
            canShip: false,
            canReceive: true,
            canDelete: false
        },
        'received': {
            text: '已收货',
            class: 'status-badge status-received',
            icon: 'fas fa-check-circle',
            canCancel: false,
            canShip: false,
            canReceive: false,
            canDelete: false
        },
        'completed': {
            text: '已完成',
            class: 'status-badge status-completed',
            icon: 'fas fa-flag-checkered',
            canCancel: false,
            canShip: false,
            canReceive: false,
            canDelete: true
        },
        'cancelled': {
            text: '已取消',
            class: 'status-badge status-cancelled',
            icon: 'fas fa-times-circle',
            canCancel: false,
            canShip: false,
            canReceive: false,
            canDelete: true
        },
        'cancelled_user': {
            text: '用户取消',
            class: 'status-badge status-cancelled-user',
            icon: 'fas fa-user-times',
            canCancel: false,
            canShip: false,
            canReceive: false,
            canDelete: true
        },
        'cancelled_admin': {
            text: '管理员取消',
            class: 'status-badge status-cancelled-admin',
            icon: 'fas fa-user-cog',
            canCancel: false,
            canShip: false,
            canReceive: false,
            canDelete: true
        },
        'cancelled_system': {
            text: '系统取消',
            class: 'status-badge status-cancelled-system',
            icon: 'fas fa-robot',
            canCancel: false,
            canShip: false,
            canReceive: false,
            canDelete: true
        }
    };

    // 取消原因选项
    const cancelReasons = [
        {value: 'timeout', text: '超时未支付'},
        {value: 'user_cancel', text: '用户取消'},
        {value: 'stock_out', text: '缺货/库存不足'},
        {value: 'price_error', text: '价格错误'},
        {value: 'address_error', text: '地址错误无法配送'},
        {value: 'user_request', text: '用户要求取消'},
        {value: 'other', text: '其他原因'}
    ];

    // 统计卡片配置
    // 统计卡片配置 - 添加更多时间筛选选项
    const statConfigs = {
        'totalOrders': {
            elementId: 'totalOrders',
            changeElementId: 'totalOrdersChange',
            timeRange: 'all',
            type: 'totalOrders',
            formatValue: (value) => value,
            formatChange: (change) => `${change > 0 ? '+' : ''}${change}%`
        },
        'todayOrders': {
            elementId: 'todayOrders',
            changeElementId: 'todayOrdersChange',
            timeRange: 'today',
            type: 'todayOrders',
            formatValue: (value) => value,
            formatChange: (change) => `${change > 0 ? '+' : ''}${change}%`
        },
        'pendingOrders': {
            elementId: 'pendingOrders',
            changeElementId: 'pendingChange',
            timeRange: 'all',
            type: 'pendingOrders',
            formatValue: (value) => value,
            formatChange: (change) => `${change > 0 ? '+' : ''}${change}%`
        },
        'totalRevenue': {
            elementId: 'totalRevenue',
            changeElementId: 'revenueChange',
            timeRange: 'all',
            type: 'totalRevenue',
            formatValue: (value) => `¥${parseFloat(value).toFixed(2)}`,
            formatChange: (change) => `${change > 0 ? '+' : ''}${change}%`
        }
    };

    // 统计数据缓存
    const statsCache = new Map();

    // 初始化页面
    initPage();

    // 初始化页面
    function initPage() {
        autoRefreshInterval = null;
        setupStatCardsHeader();
        loadAllStats();
        loadOrders();
        setupEventListeners();
        setupDatePickers();
        setupStatusFilter();
        setupTimeRangeFilter();
        setupStatsEventListeners();
        setupAutoRefresh();
        setupOrderStatusPolling(); // 添加轮询检查
        setupAutoRefresh();
    }

    // 移除WebSocket相关函数，添加轮询函数
    function setupOrderStatusPolling() {
        // 每30秒检查一次订单状态更新
        setInterval(() => {
            checkForOrderUpdates();
        }, 30000);
    }

    // 检查订单状态更新
    async function checkForOrderUpdates() {
        try {
            // 获取当前订单列表的最新状态
            const response = await fetch('/admin/orders/list?page=1&size=8');
            if (!response.ok) return;

            const data = await response.json();
            if (data.success && data.orders && data.orders.length > 0) {
                // 检查是否有订单状态发生变化
                checkOrderStatusChanges(data.orders);
            }
        } catch (error) {
            console.error('检查订单状态更新失败:', error);
        }
    }

    // 检查订单状态变化
    function checkOrderStatusChanges(newOrders) {
        // 获取当前表格中的订单
        const currentRows = document.querySelectorAll('#ordersTableBody tr[data-order-id]');
        const updatedOrders = [];

        currentRows.forEach(row => {
            const orderId = row.getAttribute('data-order-id');
            const currentStatus = row.querySelector('.status-badge')?.textContent;

            // 查找对应的新订单
            const newOrder = newOrders.find(order => order.id == orderId);
            if (newOrder) {
                const newStatus = getCombinedStatusInfo(newOrder, true).text;
                if (currentStatus !== newStatus) {
                    updatedOrders.push({
                        orderId,
                        currentStatus,
                        newStatus,
                        orderNumber: newOrder.orderNumber
                    });
                }
            }
        });

        // 如果有订单状态变化，刷新页面
        if (updatedOrders.length > 0) {
            console.log('检测到订单状态变化:', updatedOrders);
            refreshAllData();
        }
    }

    // 刷新所有数据
    function refreshAllData() {
        loadAllStats();
        loadOrders(currentPage);
        showAlert('检测到订单状态更新，正在刷新数据...', 'info');
    }

    // 设置统计卡片头部（包含刷新按钮）
    function setupStatCardsHeader() {
        const statsSection = document.querySelector('.row.mt-4');
        if (!statsSection) return;

        const headerHtml = `
            <div class="col-12 mb-3">
                <div class="d-flex justify-content-between align-items-center">
                    <h5 class="mb-0">
                        <i class="fas fa-chart-bar me-2"></i>订单统计
                    </h5>
                    <div class="d-flex gap-2">
                        <div class="dropdown">
                            <button class="admin-btn-outline btn-sm dropdown-toggle" type="button" id="refreshIntervalDropdown" data-bs-toggle="dropdown" aria-expanded="false">
                                <i class="fas fa-clock me-1"></i>自动刷新
                            </button>
                            <ul class="dropdown-menu" aria-labelledby="refreshIntervalDropdown">
                                <li><a class="dropdown-item" href="#" data-interval="0">不自动刷新</a></li>
                                <li><a class="dropdown-item" href="#" data-interval="30">30秒</a></li>
                                <li><a class="dropdown-item" href="#" data-interval="60">1分钟</a></li>
                                <li><a class="dropdown-item" href="#" data-interval="300">5分钟</a></li>
                                <li><a class="dropdown-item" href="#" data-interval="600">10分钟</a></li>
                            </ul>
                        </div>
                        <button class="admin-btn-outline btn-sm" id="manualRefreshStatsBtn">
                            <i class="fas fa-sync-alt me-1"></i>刷新统计
                        </button>
                    </div>
                </div>
            </div>
        `;

        statsSection.insertAdjacentHTML('afterbegin', headerHtml);
    }

    // 设置自动刷新
    function setupAutoRefresh() {
        // 手动刷新按钮
        const manualRefreshBtn = document.getElementById('manualRefreshStatsBtn');
        if (manualRefreshBtn) {
            manualRefreshBtn.addEventListener('click', function() {
                refreshAllStats();
            });
        }

        // 自动刷新间隔设置
        const refreshIntervalItems = document.querySelectorAll('#refreshIntervalDropdown + .dropdown-menu .dropdown-item');
        refreshIntervalItems.forEach(item => {
            item.addEventListener('click', function(e) {
                e.preventDefault();
                const interval = parseInt(this.getAttribute('data-interval'));
                setAutoRefreshInterval(interval);

                // 更新下拉按钮文本
                const dropdownBtn = document.getElementById('refreshIntervalDropdown');
                let text = '自动刷新';
                if (interval === 0) {
                    text = '不自动刷新';
                } else if (interval === 30) {
                    text = '30秒';
                } else if (interval === 60) {
                    text = '1分钟';
                } else if (interval === 300) {
                    text = '5分钟';
                } else if (interval === 600) {
                    text = '10分钟';
                }
                if (dropdownBtn) {
                    dropdownBtn.innerHTML = `<i class="fas fa-clock me-1"></i>${text}`;
                }
            });
        });

        // 默认30秒刷新
        setAutoRefreshInterval(30);
    }

    function setAutoRefreshInterval(seconds) {
        if (autoRefreshInterval) {
            clearInterval(autoRefreshInterval);
        }

        if (seconds > 0) {
            autoRefreshInterval = setInterval(() => {
                refreshAllStats();
            }, seconds * 1000);
        }
    }

    // 刷新所有统计
    function refreshAllStats() {
        loadAllStats();
        showAlert('统计信息已刷新', 'info');
    }

    // 加载所有统计信息
    function loadAllStats() {
        showStatsLoading();

        Promise.all([
            fetch('/admin/orders/stats/range?type=totalOrders&range=all').then(r => r.json()),
            fetch('/admin/orders/stats/range?type=todayOrders&range=today').then(r => r.json()),
            fetch('/admin/orders/stats/range?type=pendingOrders&range=all').then(r => r.json()),
            fetch('/admin/orders/stats/range?type=totalRevenue&range=all').then(r => r.json())
        ])
            .then(responses => {
                const stats = {
                    totalOrders: responses[0].success ? responses[0].stats.totalOrders : 0,
                    todayOrders: responses[1].success ? responses[1].stats.todayOrders : 0,
                    pendingOrders: responses[2].success ? responses[2].stats.pendingOrders : 0,
                    totalRevenue: responses[3].success ? responses[3].stats.totalRevenue : 0
                };

                updateAllStats(stats);
            })
            .catch(error => {
                console.error('加载统计信息失败:', error);
                updateAllStats({
                    totalOrders: 0,
                    todayOrders: 0,
                    pendingOrders: 0,
                    totalRevenue: 0
                });
            })
            .finally(() => {
                hideStatsLoading();
            });
    }

    // 设置日期选择器
    function setupDatePickers() {
        const today = new Date();
        const defaultEndDate = formatDateForInput(today);

        // 默认显示最近一周
        const startDate = new Date(today);
        startDate.setDate(startDate.getDate() - 7);
        const defaultStartDate = formatDateForInput(startDate);

        const startDateInput = document.getElementById('startDate');
        const endDateInput = document.getElementById('endDate');

        if (startDateInput) {
            startDateInput.value = defaultStartDate;
            startDateInput.max = defaultEndDate;
        }

        if (endDateInput) {
            endDateInput.value = defaultEndDate;
            endDateInput.max = defaultEndDate;
        }

        currentFilters.startDate = defaultStartDate;
        currentFilters.endDate = defaultEndDate;
    }

    // 设置状态筛选下拉框
    function setupStatusFilter() {
        const statusFilter = document.getElementById('statusFilter');
        if (!statusFilter) return;

        statusFilter.innerHTML = `
            <option value="">全部状态</option>
            <option value="pending">待支付</option>
            <option value="paid">已支付</option>
            <option value="shipped">已发货</option>
            <option value="received">已收货</option>
            <option value="completed">已完成</option>
            <option value="cancelled">已取消</option>
        `;
    }

    // 设置时间范围筛选
    function setupTimeRangeFilter() {
        const timeRangeContainer = document.createElement('div');
        timeRangeContainer.className = 'mb-3';
        timeRangeContainer.innerHTML = `
            <label class="form-label">时间范围</label>
            <div class="btn-group time-range-group" role="group">
                <input type="radio" class="btn-check" name="timeRange" id="timeRangeToday" value="today">
                <label class="btn btn-outline-primary" for="timeRangeToday">今天</label>

                <input type="radio" class="btn-check" name="timeRange" id="timeRangeYesterday" value="yesterday">
                <label class="btn btn-outline-primary" for="timeRangeYesterday">昨天</label>

                <input type="radio" class="btn-check" name="timeRange" id="timeRangeWeek" value="week" checked>
                <label class="btn btn-outline-primary" for="timeRangeWeek">本周</label>

                <input type="radio" class="btn-check" name="timeRange" id="timeRangeMonth" value="month">
                <label class="btn btn-outline-primary" for="timeRangeMonth">本月</label>

                <input type="radio" class="btn-check" name="timeRange" id="timeRangeYear" value="year">
                <label class="btn btn-outline-primary" for="timeRangeYear">本年</label>
            </div>
        `;

        // 插入到筛选容器中
        const filterDropdown = document.querySelector('.filter-dropdown .row');
        if (filterDropdown) {
            const statusFilterDiv = filterDropdown.querySelector('.col-6:first-child');
            if (statusFilterDiv) {
                filterDropdown.insertBefore(timeRangeContainer, statusFilterDiv.nextSibling);
            }
        }

        // 绑定时间范围选择事件
        document.querySelectorAll('input[name="timeRange"]').forEach(radio => {
            radio.addEventListener('change', function () {
                currentFilters.timeRange = this.value;
                applyTimeRangeFilter();
            });
        });
    }

    // 应用时间范围筛选
    function applyTimeRangeFilter() {
        const today = new Date();
        const endDate = formatDateForInput(today);
        let startDate = endDate;

        switch (currentFilters.timeRange) {
            case 'today':
                startDate = endDate;
                break;
            case 'yesterday':
                const yesterday = new Date(today);
                yesterday.setDate(yesterday.getDate() - 1);
                startDate = formatDateForInput(yesterday);
                break;
            case 'week':
                const weekAgo = new Date(today);
                weekAgo.setDate(weekAgo.getDate() - 7);
                startDate = formatDateForInput(weekAgo);
                break;
            case 'month':
                const monthAgo = new Date(today);
                monthAgo.setMonth(monthAgo.getMonth() - 1);
                startDate = formatDateForInput(monthAgo);
                break;
            case 'year':
                const yearAgo = new Date(today);
                yearAgo.setFullYear(yearAgo.getFullYear() - 1);
                startDate = formatDateForInput(yearAgo);
                break;
            default:
                startDate = '';
        }

        const startDateInput = document.getElementById('startDate');
        const endDateInput = document.getElementById('endDate');

        if (startDateInput) startDateInput.value = startDate;
        if (endDateInput) endDateInput.value = endDate;

        currentFilters.startDate = startDate;
        currentFilters.endDate = endDate;

        loadOrders(1);
    }

    // 格式化日期为输入框格式
    function formatDateForInput(date) {
        if (!date) return '';
        const year = date.getFullYear();
        const month = String(date.getMonth() + 1).padStart(2, '0');
        const day = String(date.getDate()).padStart(2, '0');
        return `${year}-${month}-${day}`;
    }

    // 更新所有统计数据
    function updateAllStats(stats) {
        // 总订单数
        updateStatCard('totalOrders', stats.totalOrders || 0, 0);

        // 今日订单
        updateStatCard('todayOrders', stats.todayOrders || 0, 0);

        // 待处理订单数 = 已支付的订单数
        const pendingOrders = stats.paidOrders || 0;
        updateStatCard('pendingOrders', pendingOrders, 0);

        // 总收入
        updateStatCard('totalRevenue', stats.totalRevenue || 0, 0);
    }

    // 更新单个统计卡片
    function updateStatCard(statType, value, change) {
        const config = statConfigs[statType];
        if (!config) return;

        const valueElement = document.getElementById(config.elementId);
        const changeElement = document.getElementById(config.changeElementId);

        if (valueElement) {
            valueElement.textContent = config.formatValue(value);
        }

        if (changeElement) {
            const changeClass = change > 0 ? 'positive' : change < 0 ? 'negative' : 'neutral';
            changeElement.textContent = config.formatChange(change);
            changeElement.className = `stat-change ${changeClass}`;
        }
    }

    // 设置统计下拉框事件监听器
    function setupStatsEventListeners() {
        // 统计下拉框变化事件
        document.querySelectorAll('.stat-time-select').forEach(select => {
            select.addEventListener('change', function() {
                const statType = this.getAttribute('data-stat-type');
                const timeRange = this.value;

                // 更新对应统计卡片的配置
                if (statConfigs[statType]) {
                    statConfigs[statType].timeRange = timeRange;
                }

                // 重新加载该统计卡片的数据
                loadSingleStat(statType, timeRange);
            });
        });

        // 添加刷新按钮（可选）
        const refreshBtn = document.createElement('button');
        refreshBtn.className = 'admin-btn-outline btn-sm';
        refreshBtn.innerHTML = '<i class="fas fa-sync-alt me-1"></i>刷新统计';
        refreshBtn.style.marginTop = '10px';
        refreshBtn.style.fontSize = '0.8rem';
        refreshBtn.style.padding = '3px 8px';
        refreshBtn.onclick = function() {
            // 清除缓存并重新加载所有统计
            statsCache.clear();
            loadAllStats();
            showAlert('统计信息已刷新', 'info');
        };

        // 将刷新按钮添加到统计区域
        const firstStatCard = document.querySelector('.stat-card .card-body');
        if (firstStatCard) {
            firstStatCard.appendChild(refreshBtn);
        }
    }

    // 加载单个统计
    function loadSingleStat(statType, timeRange) {
        const cacheKey = `${statType}_${timeRange}`;

        // 显示加载状态
        showSingleStatLoading(statType);

        // 对于当前的统计实现，由于后端只提供一个接口，我们使用相同的API
        fetch('/admin/orders/stats')
            .then(response => {
                if (!response.ok) {
                    throw new Error('获取统计信息失败');
                }
                return response.json();
            })
            .then(data => {
                hideSingleStatLoading(statType);
                if (data.success) {
                    // 缓存数据
                    statsCache.set(cacheKey, data.stats);

                    // 根据不同的统计类型和时间范围计算值
                    const stats = data.stats;
                    let value = 0;

                    switch (statType) {
                        case 'totalOrders':
                            if (timeRange === 'all') {
                                value = stats.totalOrders || 0;
                            } else if (timeRange === 'today') {
                                value = stats.todayOrders || 0;
                            } else if (timeRange === 'week') {
                                // 这里需要后端支持，暂时使用总订单数
                                value = stats.totalOrders || 0;
                            } else if (timeRange === 'month') {
                                value = stats.totalOrders || 0;
                            }
                            break;
                        case 'todayOrders':
                            if (timeRange === 'today') {
                                value = stats.todayOrders || 0;
                            } else if (timeRange === 'yesterday') {
                                // 需要后端支持，暂时设为0
                                value = 0;
                            }
                            break;
                        case 'pendingOrders':
                            if (timeRange === 'all') {
                                value = stats.paidOrders || 0; // 待处理 = 已支付的订单
                            } else if (timeRange === 'today') {
                                // 今天待处理的订单数，需要后端支持
                                value = stats.paidOrders || 0;
                            }
                            break;
                        case 'totalRevenue':
                            if (timeRange === 'all') {
                                value = stats.totalRevenue || 0;
                            } else if (timeRange === 'today') {
                                value = stats.todayRevenue || 0;
                            } else if (timeRange === 'week') {
                                // 需要后端支持，暂时使用总收入
                                value = stats.totalRevenue || 0;
                            } else if (timeRange === 'month') {
                                value = stats.totalRevenue || 0;
                            }
                            break;
                    }

                    // 更新统计卡片（暂时不计算变化百分比）
                    updateStatCard(statType, value, 0);
                }
            })
            .catch(error => {
                hideSingleStatLoading(statType);
                console.error(`Error loading ${statType} stats:`, error);
                updateStatCard(statType, 0, 0);
            });
    }

    // 显示统计加载状态
    function showStatsLoading() {
        document.querySelectorAll('.card-title').forEach(title => {
            if (!title.classList.contains('loading')) {
                title.classList.add('loading');
            }
        });
    }

    // 隐藏统计加载状态
    function hideStatsLoading() {
        document.querySelectorAll('.card-title').forEach(title => {
            title.classList.remove('loading');
        });
    }

    // 显示单个统计加载状态
    function showSingleStatLoading(statType) {
        const valueElement = document.getElementById(statType);
        const changeElement = document.getElementById(`${statType}Change`);

        if (valueElement) {
            valueElement.classList.add('loading');
        }
        if (changeElement) {
            changeElement.textContent = '加载中...';
            changeElement.className = 'stat-change';
        }
    }

    // 隐藏单个统计加载状态
    function hideSingleStatLoading(statType) {
        const valueElement = document.getElementById(statType);

        if (valueElement) {
            valueElement.classList.remove('loading');
        }
    }

    // 加载订单列表
    function loadOrders(page = currentPage) {
        currentPage = page;
        showTableLoading();

        // 构建查询参数
        const params = new URLSearchParams({
            page: page,
            size: pageSize
        });

        // 添加筛选条件
        if (currentFilters.status) {
            params.append('status', currentFilters.status);
        }
        if (currentFilters.keyword) {
            params.append('keyword', currentFilters.keyword);
        }
        if (currentFilters.startDate) {
            params.append('startDate', currentFilters.startDate);
        }
        if (currentFilters.endDate) {
            params.append('endDate', currentFilters.endDate);
        }

        fetch(`/admin/orders/list?${params}`)
            .then(response => {
                if (!response.ok) {
                    throw new Error(`获取订单列表失败: ${response.status}`);
                }
                return response.json();
            })
            .then(data => {
                if (data.success) {
                    updateOrdersTable(data.orders);
                    updatePagination(data.totalPages, data.totalCount, page);
                    updateRecordsDisplay(data.totalCount, page);
                } else {
                    console.error('订单列表API返回错误:', data.message);
                    showAlert('获取订单列表失败: ' + data.message, 'danger');
                }
            })
            .catch(error => {
                console.error('Error loading orders:', error);
                showAlert('获取订单列表失败，请检查网络连接', 'danger');
            })
            .finally(() => {
                // 确保一定会执行
                hideTableLoading();
            });
    }

    // 更新订单表格
    function updateOrdersTable(orders) {
        const tbody = document.querySelector('#ordersTable tbody');
        tbody.innerHTML = '';

        if (!orders || orders.length === 0) {
            tbody.innerHTML = `
            <tr id="noOrdersRow">
                <td colspan="6" class="text-center text-muted py-4">
                    <i class="fas fa-shopping-cart fa-3x mb-2 d-block opacity-50"></i>
                    <h5>暂无订单数据</h5>
                    <p class="small">尝试调整筛选条件或刷新页面</p>
                </td>
            </tr>
        `;
            return;
        }

        orders.forEach(order => {
            const orderItemCount = order.orderItems ? order.orderItems.length : 0;
            const isReservation = isReservationOrder(order);
            const statusInfo = getCombinedStatusInfo(order, true);

            // 获取用户信息（包含头像和名称）
            const userInfo = getUserInfo(order);
            const userAvatar = userInfo.avatar;
            const userName = userInfo.name;
            const userDisplayName = userInfo.displayName; // 新增：格式化显示名称

            const orderTime = formatFullDateTime(order.createdTime);

            const tr = document.createElement('tr');
            if (isReservation) {
                tr.classList.add('reservation-order-row');
            }

            tr.innerHTML = `
            <td>
                <div class="order-number">${order.orderNumber || ''}</div>
                <div class="order-meta">
                    <span class="item-count">${orderItemCount}件商品</span>
                </div>
            </td>
            <td>
                <div class="user-info">
                    <div class="user-avatar ${userAvatar ? '' : 'no-image'}">
                        ${userAvatar ?
                `<img src="${userAvatar}" alt="${userName}" onerror="this.parentElement.classList.add('no-image'); this.parentElement.innerHTML='<i class=\"fas fa-user\"></i>';">` :
                '<i class="fas fa-user"></i>'
            }
                    </div>
                    <div class="user-details">
                        <div class="user-name">
                            ${userDisplayName || '未知用户'}
                        </div>
                        ${order.recipientName ? `
                            <div class="user-address text-muted small">
                                <i class="fas fa-map-marker-alt me-1"></i>${order.recipientName}
                            </div>
                        ` : ''}
                    </div>
                </div>
            </td>
            <td>
                <div class="amount">¥${order.totalAmount?.toFixed(2) || '0.00'}</div>
            </td>
            <td>
                <span class="status-badge ${statusInfo.class}">
                    ${statusInfo.text}
                </span>
            </td>
            <td>
                <div class="order-time">${orderTime}</div>
            </td>
            <td>
                <div class="action-buttons">
                    ${getActionButtons(order, statusInfo)}
                </div>
            </td>
        `;
            tbody.appendChild(tr);
        });

        bindOrderActionEvents();
    }

    // 获取用户信息函数
    function getUserInfo(order) {
        let userName = '';
        let userAvatar = null;
        let displayName = '';

        // 1. 优先从user对象获取信息
        if (order.user) {
            userName = order.user.username || order.user.name || '';
            userAvatar = order.user.avatar || null;

            // 格式化显示名称："S songjiang" 格式
            if (userName) {
                const firstLetter = userName.charAt(0).toUpperCase();
                displayName = `${firstLetter} ${userName}`;
            }
        }

        // 2. 如果没有用户信息但有userId
        else if (order.userId) {
            // 可以尝试获取用户信息，或者显示用户ID
            displayName = `用户 ${order.userId}`;
        }

        // 3. 使用收货人信息作为备选
        else if (order.recipientName) {
            displayName = order.recipientName;
            if (order.recipientPhone) {
                displayName += ` (${order.recipientPhone})`;
            }
        }

        // 4. 都没有则显示未知
        else {
            displayName = '未知用户';
        }

        return {
            name: userName,
            avatar: userAvatar,
            displayName: displayName
        };
    }

    // 判断是否为预订订单
    function isReservationOrder(order) {
        return order.preorderId ||
            (order.note && (order.note.includes('预订订单') || order.note.includes('预订ID'))) ||
            order.deliveryTime;
    }

    // 获取合并的状态信息
    function getCombinedStatusInfo(order, forList = true) {
        let status = order.status;
        let cancelReason = order.cancelReason;
        let cancelledBy = order.cancelledBy;

        // 如果是列表显示（forList为true），只显示简单的"已取消"
        if (forList && status === 'cancelled') {
            return {
                text: '已取消',
                class: 'status-badge status-cancelled',
                icon: 'fas fa-times-circle',
                canCancel: false,
                canShip: false,
                canReceive: false,
                canDelete: true
            };
        }

        // 如果是详情显示，显示详细分类
        if (status === 'cancelled') {
            if (cancelledBy === 'user') {
                return combinedStatusMap.cancelled_user;
            } else if (cancelledBy === 'admin') {
                return combinedStatusMap.cancelled_admin;
            } else if (cancelledBy === 'system') {
                return combinedStatusMap.cancelled_system;
            } else if (cancelReason && cancelReason.includes('超时')) {
                return combinedStatusMap.cancelled_system;
            } else if (cancelReason && cancelReason.includes('用户')) {
                return combinedStatusMap.cancelled_user;
            }
            // 默认返回通用的已取消状态
            return combinedStatusMap.cancelled;
        }

        return combinedStatusMap[status] || combinedStatusMap.pending;
    }

    // 格式化完整日期时间
    function formatFullDateTime(dateString) {
        if (!dateString) return '未知时间';

        try {
            const date = new Date(dateString);
            const year = date.getFullYear();
            const month = String(date.getMonth() + 1).padStart(2, '0');
            const day = String(date.getDate()).padStart(2, '0');
            const hours = String(date.getHours()).padStart(2, '0');
            const minutes = String(date.getMinutes()).padStart(2, '0');
            const seconds = String(date.getSeconds()).padStart(2, '0');

            return `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`;
        } catch (e) {
            return dateString;
        }
    }

    // 获取操作按钮HTML
    function getActionButtons(order, statusInfo) {
        let buttons = '';

        // 查看详情按钮
        buttons += `
            <button class="action-btn btn-view" 
                    data-order-id="${order.id}" 
                    data-order-number="${order.orderNumber}"
                    title="查看详情">
                <i class="fas fa-eye"></i>
                <span>查看</span>
            </button>
        `;

        // 发货按钮
        if (statusInfo.canShip) {
            buttons += `
                <button class="action-btn btn-ship" 
                        data-order-id="${order.id}"
                        data-order-number="${order.orderNumber}"
                        title="发货">
                    <i class="fas fa-shipping-fast"></i>
                    <span>发货</span>
                </button>
            `;
        }

        // 确认收货按钮
        if (statusInfo.canReceive) {
            buttons += `
                <button class="action-btn btn-receive" 
                        data-order-id="${order.id}"
                        data-order-number="${order.orderNumber}"
                        title="确认收货">
                    <i class="fas fa-check-circle"></i>
                    <span>收货</span>
                </button>
            `;
        }

        // 取消按钮
        if (statusInfo.canCancel) {
            buttons += `
                <button class="action-btn btn-cancel" 
                        data-order-id="${order.id}"
                        data-order-number="${order.orderNumber}"
                        title="取消订单">
                    <i class="fas fa-times"></i>
                    <span>取消</span>
                </button>
            `;
        }

        // 删除按钮
        if (statusInfo.canDelete) {
            buttons += `
                <button class="action-btn btn-delete" 
                        data-order-id="${order.id}"
                        data-order-number="${order.orderNumber}"
                        title="删除订单">
                    <i class="fas fa-trash"></i>
                    <span>删除</span>
                </button>
            `;
        }

        return buttons;
    }

    // 绑定订单操作事件
    function bindOrderActionEvents() {
        // 查看详情
        document.querySelectorAll('.btn-view').forEach(btn => {
            btn.addEventListener('click', function () {
                const orderId = this.getAttribute('data-order-id');
                viewOrderDetails(orderId);
            });
        });

        // 发货
        document.querySelectorAll('.btn-ship').forEach(btn => {
            btn.addEventListener('click', function () {
                currentOrderId = this.getAttribute('data-order-id');
                currentOrderNumber = this.getAttribute('data-order-number');
                showShipConfirmModal();
            });
        });

        // 确认收货
        document.querySelectorAll('.btn-receive').forEach(btn => {
            btn.addEventListener('click', function () {
                currentOrderId = this.getAttribute('data-order-id');
                currentOrderNumber = this.getAttribute('data-order-number');
                showReceiveConfirmModal();
            });
        });

        // 取消订单
        document.querySelectorAll('.btn-cancel').forEach(btn => {
            btn.addEventListener('click', function () {
                currentOrderId = this.getAttribute('data-order-id');
                currentOrderNumber = this.getAttribute('data-order-number');
                showCancelConfirmModal();
            });
        });

        // 删除订单
        document.querySelectorAll('.btn-delete').forEach(btn => {
            btn.addEventListener('click', function () {
                currentOrderId = this.getAttribute('data-order-id');
                currentOrderNumber = this.getAttribute('data-order-number');
                showDeleteConfirmModal();
            });
        });
    }

    // 查看订单详情
    function viewOrderDetails(orderId) {
        showModalLoading('orderDetailsModal');
        fetch(`/admin/orders/${orderId}/detail`)
            .then(response => {
                if (!response.ok) {
                    throw new Error('获取订单详情失败');
                }
                return response.json();
            })
            .then(data => {
                hideModalLoading('orderDetailsModal');
                if (data.success) {
                    displayOrderDetails(data.order);
                } else {
                    showAlert('获取订单详情失败: ' + data.message, 'danger');
                }
            })
            .catch(error => {
                hideModalLoading('orderDetailsModal');
                console.error('Error loading order details:', error);
                showAlert('获取订单详情失败，请检查网络连接', 'danger');
            });
    }

    // 显示订单详情
    function displayOrderDetails(order) {
        const statusInfo = getCombinedStatusInfo(order, false);
        const isReservation = isReservationOrder(order);
        const isCancelled = order.status === 'cancelled';

        // 更新模态框标题
        document.getElementById('orderNumber').textContent = order.orderNumber;
        document.getElementById('detailOrderNumber').textContent = order.orderNumber;

        // 基本信息
        document.getElementById('detailOrderTime').textContent = formatFullDateTime(order.createdTime);

        // 订单状态（现在在卡片头部显示）
        const statusBadge = document.getElementById('detailOrderStatus');
        statusBadge.className = `status-badge ${statusInfo.class}`;
        statusBadge.textContent = statusInfo.text;

        // 支付信息
        document.getElementById('detailPaymentMethod').textContent = order.paymentMethod || '未支付';

        // 金额信息
        document.getElementById('detailOrderAmount').textContent = `¥${order.totalAmount?.toFixed(2) || '0.00'}`;

        // 收货人信息 - 直接从订单表获取
        document.getElementById('detailRecipient').textContent = order.recipientName || '未填写';
        document.getElementById('detailPhone').textContent = order.recipientPhone || '未填写';

        // 收货地址 - 使用订单表中的shippingAddress
        let shippingAddress = order.shippingAddress || '未填写地址';
        document.getElementById('detailAddress').textContent = shippingAddress;

        // 配送时间
        const deliveryTimeSection = document.getElementById('deliveryTimeSection');
        if (order.deliveryTime) {
            deliveryTimeSection.style.display = 'block';
            document.getElementById('detailDeliveryTime').textContent = order.deliveryTime;
        } else {
            deliveryTimeSection.style.display = 'none';
        }

        // 取消信息显示
        const cancelInfoSection = document.getElementById('cancelInfoSection');

        if (isCancelled) {
            cancelInfoSection.style.display = 'block';

            // 使用智能判断函数获取取消信息
            const cancellationInfo = getCancellationInfo(order);

            document.getElementById('detailCancelReason').textContent = cancellationInfo.reason;
            document.getElementById('detailCancelledBy').textContent = cancellationInfo.by;
            document.getElementById('detailCancelTime').textContent = formatFullDateTime(cancellationInfo.time);
            document.getElementById('detailCancelNote').textContent = cancellationInfo.note || '无';

            console.log('显示取消信息:', cancellationInfo);
        } else {
            cancelInfoSection.style.display = 'none';
            console.log('订单未取消，不显示取消信息');
        }

        // 预订订单特殊信息
        const reservationInfoSection = document.getElementById('reservationInfoSection');
        if (isReservation) {
            reservationInfoSection.style.display = 'block';
            document.getElementById('detailPreorderId').textContent = order.preorderId || '无';

            // 解析预订备注
            let reservationNote = order.note || '';
            if (reservationNote.includes('预订订单 - ')) {
                reservationNote = reservationNote.replace('预订订单 - ', '');
            }
            if (reservationNote.includes('预订ID:')) {
                reservationNote = reservationNote.split('预订ID:')[0].trim();
            }
            document.getElementById('detailReservationNote').textContent = reservationNote || '无备注';
        } else {
            reservationInfoSection.style.display = 'none';
        }

        // 商品清单
        displayOrderItems(order.orderItems);

        // 计算并显示订单汇总
        const subtotal = order.orderItems?.reduce((sum, item) => sum + (item.totalPrice || 0), 0) || 0;
        const shippingFee = 0;
        const discount = 0;
        const total = order.totalAmount || subtotal;

        document.getElementById('subtotalAmount').textContent = '¥' + subtotal.toFixed(2);
        document.getElementById('shippingFee').textContent = '¥' + shippingFee.toFixed(2);
        document.getElementById('discountAmount').textContent = '¥' + discount.toFixed(2);
        document.getElementById('totalAmount').textContent = '¥' + total.toFixed(2);

        // 订单备注
        const orderRemark = order.note || '';
        let displayRemark = orderRemark;
        if (isReservation && orderRemark.includes('预订ID:')) {
            displayRemark = orderRemark.split('预订ID:')[0].trim();
        }
        document.getElementById('detailRemark').textContent = displayRemark || '无备注';

        // 显示操作按钮
        updateActionButtons(order);

        // 显示模态框
        const modal = new bootstrap.Modal(document.getElementById('orderDetailsModal'));
        modal.show();
    }

    // 智能判断取消信息的函数
    function getCancellationInfo(order) {
        const result = {
            reason: '未指定',
            by: '系统',
            time: order.updatedTime || order.createdTime,
            note: order.note || ''
        };

        // 如果有取消原因，使用它
        if (order.cancelReason) {
            // 映射取消原因代码为中文
            const reasonMap = {
                'user_cancel': '用户取消',
                'timeout': '超时未支付',
                'stock_out': '缺货/库存不足',
                'price_error': '价格错误',
                'address_error': '地址错误无法配送',
                'user_request': '用户要求取消',
                'other': '其他原因'
            };
            result.reason = reasonMap[order.cancelReason] || order.cancelReason;
        }

        // 如果有取消人信息，使用它
        if (order.cancelledBy) {
            if (order.cancelledBy === 'user') {
                result.by = order.user ? `用户 ${order.user.username} (ID:${order.userId})` : `用户 (ID:${order.userId})`;
            } else if (order.cancelledBy === 'admin') {
                // 尝试获取当前管理员用户名
                const adminName = document.querySelector('.admin-navbar .admin-username')?.textContent ||
                    document.querySelector('.admin-navbar-right span')?.textContent ||
                    '管理员';
                result.by = `商家 ${adminName}`;
            } else if (order.cancelledBy === 'system') {
                result.by = '系统';
            } else {
                result.by = order.cancelledBy;
            }
        } else {
            // 根据取消原因推断取消人
            if (result.reason.includes('用户')) {
                result.by = '用户';
            } else if (result.reason.includes('超时')) {
                result.by = '系统';
            } else {
                result.by = '管理员';
            }
        }

        // 使用取消时间
        if (order.cancelledTime) {
            result.time = order.cancelledTime;
        }

        return result;
    }

    // 显示订单商品清单
    function displayOrderItems(orderItems) {
        const itemsList = document.getElementById('orderItemsList');
        const itemsCount = document.getElementById('itemsCount');
        const totalItemsCount = document.getElementById('totalItemsCount');

        itemsList.innerHTML = '';

        if (!orderItems || orderItems.length === 0) {
            itemsList.innerHTML = `
            <div class="empty-items">
                <i class="fas fa-box-open"></i>
                <p>暂无商品信息</p>
            </div>
        `;
            itemsCount.textContent = '(共 0 件商品)';
            totalItemsCount.textContent = '0件';
            return;
        }

        // 计算商品总数
        const totalQuantity = orderItems.reduce((sum, item) => sum + (item.quantity || 0), 0);

        itemsCount.textContent = `(共 ${orderItems.length} 种商品)`;
        totalItemsCount.textContent = `${totalQuantity}件`;

        orderItems.forEach((item, index) => {
            const itemDiv = document.createElement('div');
            itemDiv.className = 'order-item';
            itemDiv.innerHTML = `
            <img src="${item.flowerImage || '/images/default-flower.jpg'}" 
                 alt="${item.flowerName}" 
                 class="order-item-image"
                 onerror="this.src='/images/default-flower.jpg'">
            <div class="order-item-info">
                <div class="order-item-name">${item.flowerName || '未命名商品'}</div>
                <div class="order-item-meta">
                    <span class="order-item-quantity">数量: ${item.quantity || 0}</span>
                    <span class="order-item-unit-price">单价: ¥${item.unitPrice?.toFixed(2) || '0.00'}</span>
                </div>
            </div>
            <div class="order-item-price">
                <div class="order-item-total-price">¥${item.totalPrice?.toFixed(2) || '0.00'}</div>
            </div>
        `;
            itemsList.appendChild(itemDiv);
        });

        // 如果商品数量超过5个，显示滚动提示
        if (orderItems.length > 5) {
            const scrollHint = document.createElement('div');
            scrollHint.className = 'text-center py-2 border-top';
            scrollHint.innerHTML = `
            <small class="text-muted">
                <i class="fas fa-chevron-down me-1"></i>共 ${orderItems.length} 件商品，滚动查看更多
            </small>
        `;
            itemsList.appendChild(scrollHint);
        }
    }

    // 根据订单状态更新操作按钮
    function updateActionButtons(order) {
        const statusInfo = getCombinedStatusInfo(order);
        const shipBtn = document.getElementById('shipOrderBtn');
        const receiveBtn = document.getElementById('receiveOrderBtn');
        const cancelBtn = document.getElementById('cancelOrderBtn');
        const deleteBtn = document.getElementById('deleteOrderBtn');

        // 重置所有按钮
        shipBtn.style.display = 'none';
        receiveBtn.style.display = 'none';
        cancelBtn.style.display = 'none';
        deleteBtn.style.display = 'none';

        // 如果订单已取消或已完成，只显示删除按钮
        if (order.status === 'cancelled' || order.status === 'completed') {
            deleteBtn.style.display = 'inline-block';
            deleteBtn.onclick = function () {
                const modal = bootstrap.Modal.getInstance(document.getElementById('orderDetailsModal'));
                if (modal) modal.hide();
                showDeleteConfirmModal();
            };
            return;
        }

        // 根据状态显示相应按钮
        if (statusInfo.canShip) {
            shipBtn.style.display = 'inline-block';
            shipBtn.onclick = function () {
                const modal = bootstrap.Modal.getInstance(document.getElementById('orderDetailsModal'));
                if (modal) modal.hide();
                showShipConfirmModal();
            };
        }

        if (statusInfo.canReceive) {
            receiveBtn.style.display = 'inline-block';
            receiveBtn.onclick = function () {
                const modal = bootstrap.Modal.getInstance(document.getElementById('orderDetailsModal'));
                if (modal) modal.hide();
                showReceiveConfirmModal();
            };
        }

        if (statusInfo.canCancel) {
            cancelBtn.style.display = 'inline-block';
            cancelBtn.onclick = function () {
                const modal = bootstrap.Modal.getInstance(document.getElementById('orderDetailsModal'));
                if (modal) modal.hide();
                showCancelConfirmModal();
            };
        }

        if (statusInfo.canDelete) {
            deleteBtn.style.display = 'inline-block';
            deleteBtn.onclick = function () {
                const modal = bootstrap.Modal.getInstance(document.getElementById('orderDetailsModal'));
                if (modal) modal.hide();
                showDeleteConfirmModal();
            };
        }
    }

    // 显示模态框
    function showShipConfirmModal() {
        document.getElementById('shipOrderNumber').textContent = currentOrderNumber;

        // 获取模态框元素
        const modalElement = document.getElementById('shipConfirmModal');

        // 移除可能导致问题的aria-hidden属性
        modalElement.removeAttribute('aria-hidden');

        // 显示模态框
        const modal = new bootstrap.Modal(modalElement, {
            backdrop: 'static',
            keyboard: true
        });

        // 监听模态框事件
        modalElement.addEventListener('hidden.bs.modal', function () {
            // 模态框关闭后清理
            this.style.display = 'none';
            this.setAttribute('aria-hidden', 'true');
        });

        modalElement.addEventListener('shown.bs.modal', function () {
            // 模态框显示时设置正确属性
            this.setAttribute('aria-hidden', 'false');
            // 设置焦点到确认按钮
            setTimeout(() => {
                document.getElementById('confirmShipBtn').focus();
            }, 100);
        });

        modal.show();
    }

    // 显示确认收货模态框
    function showReceiveConfirmModal() {
        document.getElementById('receiveOrderNumber').textContent = currentOrderNumber;
        const modal = new bootstrap.Modal(document.getElementById('receiveConfirmModal'));
        modal.show();
    }

    // 显示取消订单确认模态框
    function showCancelConfirmModal() {
        document.getElementById('cancelOrderNumber').textContent = currentOrderNumber;

        // 生成取消原因选项
        const cancelReasonSelect = document.getElementById('cancelReasonSelect');
        cancelReasonSelect.innerHTML = '<option value="">请选择取消原因</option>';
        cancelReasons.forEach(reason => {
            cancelReasonSelect.innerHTML += `<option value="${reason.value}">${reason.text}</option>`;
        });

        const modal = new bootstrap.Modal(document.getElementById('cancelConfirmModal'));
        modal.show();
    }

    // 显示删除确认模态框
    function showDeleteConfirmModal() {
        document.getElementById('deleteOrderNumber').textContent = currentOrderNumber;
        const modal = new bootstrap.Modal(document.getElementById('deleteConfirmModal'));
        modal.show();
    }

    // 发货订单
    async function shipOrder() {
        showModalLoading('shipConfirmModal');

        try {
            const result = await handleApiCall(`/admin/orders/${currentOrderId}/ship`, {
                method: 'POST',
                body: JSON.stringify({})
            });

            if (result && result.success) {
                showAlert('订单发货成功', 'success');

                // 关闭所有模态框
                closeAllModals();

                // 延迟刷新确保模态框完全关闭
                setTimeout(() => {
                    loadOrders(currentPage);
                    loadAllStats();
                }, 300);

            } else {
                throw new Error(result?.message || '发货失败');
            }
        } catch (error) {
            console.error('发货失败:', error);
            showAlert(`发货失败: ${error.message}`, 'danger');
        } finally {
            hideModalLoading('shipConfirmModal');
        }
    }

    // 确认收货
    async function receiveOrder() {
        showModalLoading('receiveConfirmModal');

        try {
            const response = await fetch(`/admin/orders/${currentOrderId}/status`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify({status: 'received'})
            });

            if (!response.ok) throw new Error('确认收货失败');

            const data = await response.json();
            hideModalLoading('receiveConfirmModal');

            if (data.success) {
                showAlert('订单已确认收货', 'success');
                closeModal('receiveConfirmModal');

                // 立即刷新页面数据
                await Promise.all([
                    loadOrders(currentPage),
                    loadAllStats()
                ]);

                showAlert('页面已刷新', 'info');
            } else {
                showAlert('确认收货失败: ' + data.message, 'danger');
            }
        } catch (error) {
            hideModalLoading('receiveConfirmModal');
            console.error('Error confirming receipt:', error);
            showAlert('确认收货失败，请检查网络连接', 'danger');
        }
    }

    // 取消订单
    async function cancelOrder() {
        const cancelReason = document.getElementById('cancelReasonSelect').value;
        const cancelNote = document.getElementById('cancelNote').value;

        if (!cancelReason) {
            showAlert('请选择取消原因', 'warning');
            return;
        }

        showModalLoading('cancelConfirmModal');

        try {
            const cancelData = {
                status: 'cancelled',
                cancelReason: cancelReason,
                cancelNote: cancelNote,
                cancelledBy: 'admin'
            };

            const response = await fetch(`/admin/orders/${currentOrderId}/status`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify(cancelData)
            });

            if (!response.ok) throw new Error('取消订单失败');

            const data = await response.json();
            hideModalLoading('cancelConfirmModal');

            if (data.success) {
                showAlert('订单取消成功', 'success');
                closeModal('cancelConfirmModal');

                // 立即刷新页面数据
                await Promise.all([
                    loadOrders(currentPage),
                    loadAllStats()
                ]);

                showAlert('页面已刷新', 'info');
            } else {
                showAlert('取消订单失败: ' + data.message, 'danger');
            }
        } catch (error) {
            hideModalLoading('cancelConfirmModal');
            console.error('Error cancelling order:', error);
            showAlert('取消订单失败，请检查网络连接', 'danger');
        }
    }

    // 删除订单
    async function deleteOrder() {
        showModalLoading('deleteConfirmModal');

        try {
            const response = await fetch(`/admin/orders/${currentOrderId}`, {
                method: 'DELETE'
            });

            if (!response.ok) throw new Error('删除订单失败');

            const data = await response.json();
            hideModalLoading('deleteConfirmModal');

            if (data.success) {
                showAlert('订单删除成功', 'success');
                closeModal('deleteConfirmModal');

                // 立即刷新页面数据
                await Promise.all([
                    loadOrders(currentPage),
                    loadAllStats()
                ]);

                showAlert('页面已刷新', 'info');
            } else {
                showAlert('删除订单失败: ' + data.message, 'danger');
            }
        } catch (error) {
            hideModalLoading('deleteConfirmModal');
            console.error('Error deleting order:', error);
            showAlert('删除订单失败，请检查网络连接', 'danger');
        }
    }

    // 更新分页
    function updatePagination(totalPages, totalCount, currentPage) {
        this.totalPages = totalPages;
        this.totalRecords = totalCount;
        this.currentPage = currentPage;

        const paginationContainer = document.getElementById('paginationContainer');
        paginationContainer.innerHTML = '';

        if (totalPages <= 1) return;

        // 上一页按钮
        const prevLi = document.createElement('li');
        prevLi.className = `page-item ${currentPage === 1 ? 'disabled' : ''}`;
        prevLi.innerHTML = `
            <a class="page-link" href="#" data-page="${currentPage - 1}" aria-label="Previous">
                <i class="fas fa-chevron-left"></i>
                <span class="d-none d-md-inline">上一页</span>
            </a>
        `;
        paginationContainer.appendChild(prevLi);

        // 页码按钮
        const startPage = Math.max(1, currentPage - 2);
        const endPage = Math.min(totalPages, startPage + 4);

        for (let i = startPage; i <= endPage; i++) {
            const li = document.createElement('li');
            li.className = `page-item ${i === currentPage ? 'active' : ''}`;
            li.innerHTML = `<a class="page-link" href="#" data-page="${i}">${i}</a>`;
            paginationContainer.appendChild(li);
        }

        // 下一页按钮
        const nextLi = document.createElement('li');
        nextLi.className = `page-item ${currentPage === totalPages ? 'disabled' : ''}`;
        nextLi.innerHTML = `
            <a class="page-link" href="#" data-page="${currentPage + 1}" aria-label="Next">
                <span class="d-none d-md-inline">下一页</span>
                <i class="fas fa-chevron-right"></i>
            </a>
        `;
        paginationContainer.appendChild(nextLi);

        // 绑定分页点击事件
        paginationContainer.querySelectorAll('.page-link').forEach(link => {
            link.addEventListener('click', function (e) {
                e.preventDefault();
                const page = parseInt(this.getAttribute('data-page'));
                if (page >= 1 && page <= totalPages && page !== currentPage) {
                    loadOrders(page);
                }
            });
        });
    }

    // 更新记录显示
    function updateRecordsDisplay(totalCount, currentPage) {
        const startRecord = (currentPage - 1) * pageSize + 1;
        const endRecord = Math.min(currentPage * pageSize, totalCount);

        document.getElementById('startRecord').textContent = totalCount > 0 ? startRecord : 0;
        document.getElementById('endRecord').textContent = totalCount > 0 ? endRecord : 0;
        document.getElementById('totalRecords').textContent = totalCount;
    }

    // 设置事件监听器
    function setupEventListeners() {
        // 搜索按钮
        const searchBtn = document.getElementById('searchBtn');
        if (searchBtn) {
            searchBtn.addEventListener('click', applyFilters);
        }

        const searchFilter = document.getElementById('searchFilter');
        if (searchFilter) {
            searchFilter.addEventListener('keypress', function (e) {
                if (e.key === 'Enter') {
                    applyFilters();
                }
            });
        }

        // 筛选应用按钮
        const applyFiltersBtn = document.getElementById('applyFiltersBtn');
        if (applyFiltersBtn) {
            applyFiltersBtn.addEventListener('click', applyFilters);
        }

        // 重置筛选按钮
        const resetFiltersBtn = document.getElementById('resetFiltersBtn');
        if (resetFiltersBtn) {
            resetFiltersBtn.addEventListener('click', resetFilters);
        }

        // 导出按钮
        const exportBtn = document.getElementById('exportBtn');
        if (exportBtn) {
            exportBtn.addEventListener('click', exportOrders);
        }

        // 发货确认按钮
        const confirmShipBtn = document.getElementById('confirmShipBtn');
        if (confirmShipBtn) {
            // 移除旧的事件监听器
            confirmShipBtn.removeEventListener('click', shipOrder);
            // 添加新的事件监听器
            confirmShipBtn.addEventListener('click', function(e) {
                e.preventDefault();
                e.stopPropagation();
                shipOrder();
            });
        }

        // 确认收货按钮
        const confirmReceiveBtn = document.getElementById('confirmReceiveBtn');
        if (confirmReceiveBtn) {
            confirmReceiveBtn.addEventListener('click', receiveOrder);
        }

        // 取消订单确认按钮
        const confirmCancelBtn = document.getElementById('confirmCancelBtn');
        if (confirmCancelBtn) {
            confirmCancelBtn.addEventListener('click', cancelOrder);
        }

        // 删除订单确认按钮
        const confirmDeleteBtn = document.getElementById('confirmDeleteBtn');
        if (confirmDeleteBtn) {
            confirmDeleteBtn.addEventListener('click', deleteOrder);
        }

        // 日期输入框变化
        const startDate = document.getElementById('startDate');
        if (startDate) {
            startDate.addEventListener('change', updateDateFilters);
        }

        const endDate = document.getElementById('endDate');
        if (endDate) {
            endDate.addEventListener('change', updateDateFilters);
        }

        // 状态筛选
        const statusFilter = document.getElementById('statusFilter');
        if (statusFilter) {
            statusFilter.addEventListener('change', function () {
                currentFilters.status = this.value;
            });
        }
    }

    // 应用筛选条件
    function applyFilters() {
        const searchFilter = document.getElementById('searchFilter');
        const statusFilter = document.getElementById('statusFilter');
        const startDate = document.getElementById('startDate');
        const endDate = document.getElementById('endDate');

        if (searchFilter) currentFilters.keyword = searchFilter.value.trim();
        if (statusFilter) currentFilters.status = statusFilter.value;
        if (startDate) currentFilters.startDate = startDate.value;
        if (endDate) currentFilters.endDate = endDate.value;

        loadOrders(1);
    }

    // 重置筛选条件
    function resetFilters() {
        const searchFilter = document.getElementById('searchFilter');
        const statusFilter = document.getElementById('statusFilter');
        const startDate = document.getElementById('startDate');
        const endDate = document.getElementById('endDate');

        if (searchFilter) searchFilter.value = '';
        if (statusFilter) statusFilter.value = '';

        // 重置日期为最近一周
        const today = new Date();
        const weekAgo = new Date();
        weekAgo.setDate(today.getDate() - 7);

        if (startDate) startDate.value = formatDateForInput(weekAgo);
        if (endDate) endDate.value = formatDateForInput(today);

        // 重置时间范围选择
        const weekRadio = document.getElementById('timeRangeweek');
        if (weekRadio) weekRadio.checked = true;

        currentFilters = {
            status: '',
            keyword: '',
            startDate: formatDateForInput(weekAgo),
            endDate: formatDateForInput(today),
            timeRange: 'week'
        };

        loadOrders(1);
    }

    // 更新日期筛选条件
    function updateDateFilters() {
        const startDate = document.getElementById('startDate');
        const endDate = document.getElementById('endDate');

        if (startDate && endDate) {
            const startValue = startDate.value;
            const endValue = endDate.value;

            if (startValue && endValue && startValue > endValue) {
                showAlert('开始日期不能晚于结束日期', 'warning');
                return;
            }

            currentFilters.startDate = startValue;
            currentFilters.endDate = endValue;
        }
    }

    // 导出订单
    function exportOrders() {
        // 构建导出URL参数
        const params = new URLSearchParams();

        if (currentFilters.status) {
            params.append('status', currentFilters.status);
        }
        if (currentFilters.keyword) {
            params.append('keyword', currentFilters.keyword);
        }
        if (currentFilters.startDate) {
            params.append('startDate', currentFilters.startDate);
        }
        if (currentFilters.endDate) {
            params.append('endDate', currentFilters.endDate);
        }

        // 打开导出链接
        window.open(`/admin/orders/export?${params.toString()}`, '_blank');
    }

    function showTableLoading() {
        const tbody = document.querySelector('#ordersTable tbody');
        if (tbody) {
            // 先移除所有现有的加载状态
            const existingLoading = tbody.querySelector('.loading-row');
            if (existingLoading) {
                existingLoading.remove();
            }

            const tr = document.createElement('tr');
            tr.className = 'loading-row';
            tr.innerHTML = `
            <td colspan="6" class="text-center py-5">
                <div class="loading-spinner"></div>
                <div class="mt-2">加载中...</div>
            </td>
        `;
            tbody.appendChild(tr);
        }
    }

    function hideTableLoading() {
        const tbody = document.querySelector('#ordersTable tbody');
        if (tbody) {
            const loadingRows = tbody.querySelectorAll('.loading-row');
            loadingRows.forEach(row => row.remove());
        }
    }

    function showModalLoading(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) {
            const btn = modal.querySelector('.modal-footer .btn-primary, .modal-footer .btn-success, .modal-footer .btn-danger');
            if (btn) {
                btn.innerHTML = '<div class="spinner-border spinner-border-sm me-2"></div>处理中...';
                btn.disabled = true;
            }
        }
    }

    function hideModalLoading(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) {
            const btn = modal.querySelector('.modal-footer .btn-primary, .modal-footer .btn-success, .modal-footer .btn-danger');
            if (btn) {
                btn.innerHTML = '确认';
                btn.disabled = false;
            }
        }
    }

    // 显示提示消息
    function showAlert(message, type) {
        // 移除现有警告
        const existingAlerts = document.querySelectorAll('.alert-message');
        existingAlerts.forEach(alert => {
            alert.remove();
        });

        const alertDiv = document.createElement('div');
        alertDiv.className = `alert alert-${type} alert-message fade show`;
        alertDiv.innerHTML = `
            <div class="d-flex align-items-center">
                <i class="fas fa-${type === 'success' ? 'check-circle' : type === 'warning' ? 'exclamation-triangle' : type === 'danger' ? 'times-circle' : 'info-circle'} me-2"></i>
                <div>${message}</div>
            </div>
            <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
        `;

        // 添加到页面
        const alertContainer = document.getElementById('alertContainer') || document.body;
        alertContainer.appendChild(alertDiv);

        // 自动移除
        setTimeout(() => {
            if (alertDiv.parentNode) {
                alertDiv.remove();
            }
        }, 3000);
    }

    function closeModal(modalId) {
        const modalElement = document.getElementById(modalId);
        if (modalElement) {
            const modal = bootstrap.Modal.getInstance(modalElement);
            if (modal) {
                modal.hide();
            }
        }
    }

    // 设置WebSocket连接
    function setupWebSocketConnection() {
        const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const wsUrl = `${protocol}//${window.location.host}/api/ws/order-status`;
        // 或者如果您的WebSocket配置不同，可能是：
        // const wsUrl = `${protocol}//${window.location.host}/ws`;

        try {
            orderStatusWebSocket = new WebSocket(wsUrl);

            orderStatusWebSocket.onopen = function() {
                console.log('WebSocket连接已建立');
            };

            orderStatusWebSocket.onmessage = function(event) {
                try {
                    const data = JSON.parse(event.data);
                    handleOrderStatusUpdate(data);
                } catch (error) {
                    console.error('解析WebSocket消息失败:', error);
                }
            };

            orderStatusWebSocket.onerror = function(error) {
                console.error('WebSocket错误:', error);
            };

            orderStatusWebSocket.onclose = function() {
                console.log('WebSocket连接已关闭');
                // 5秒后尝试重连
                setTimeout(setupWebSocketConnection, 5000);
            };
        } catch (error) {
            console.error('WebSocket连接失败:', error);
        }
    }

    // 处理订单状态更新
    function handleOrderStatusUpdate(data) {
        if (data.type === 'order_status_update' && data.order) {
            const updatedOrder = data.order;
            const orderId = updatedOrder.id;

            // 更新表格中的订单行
            updateOrderRowInTable(orderId, updatedOrder);

            // 如果当前打开的详情是此订单，更新详情
            if (currentOrderId === orderId && document.getElementById('orderDetailsModal').classList.contains('show')) {
                displayOrderDetails(updatedOrder);
            }

            // 刷新统计数据
            refreshAllStats();

            // 显示通知
            showStatusUpdateNotification(updatedOrder);
        }
    }

    // 更新表格中的订单行
    function updateOrderRowInTable(orderId, order) {
        const row = document.querySelector(`tr[data-order-id="${orderId}"]`) ||
            document.querySelector(`.btn-view[data-order-id="${orderId}"]`)?.closest('tr');

        if (row) {
            const orderItemCount = order.orderItems ? order.orderItems.length : 0;
            const isReservation = isReservationOrder(order);
            const statusInfo = getCombinedStatusInfo(order, true);
            const userInfo = getUserInfo(order);
            const orderTime = formatFullDateTime(order.createdTime);

            // 更新用户信息单元格
            const userCell = row.querySelector('td:nth-child(2)');
            if (userCell) {
                const userAvatar = userInfo.avatar;
                const userDisplayName = userInfo.displayName;

                userCell.innerHTML = `
                <div class="user-info">
                    <div class="user-avatar ${userAvatar ? '' : 'no-image'}">
                        ${userAvatar ?
                    `<img src="${userAvatar}" alt="${userInfo.name}" onerror="this.parentElement.classList.add('no-image'); this.parentElement.innerHTML='<i class=\"fas fa-user\"></i>';">` :
                    '<i class="fas fa-user"></i>'
                }
                    </div>
                    <div class="user-details">
                        <div class="user-name">
                            ${userDisplayName || '未知用户'}
                        </div>
                        ${order.recipientName ? `
                            <div class="user-address text-muted small">
                                <i class="fas fa-map-marker-alt me-1"></i>${order.recipientName}
                            </div>
                        ` : ''}
                    </div>
                </div>
            `;
            }

            // 更新状态单元格
            const statusCell = row.querySelector('td:nth-child(4)');
            if (statusCell) {
                statusCell.innerHTML = `<span class="status-badge ${statusInfo.class}">${statusInfo.text}</span>`;
            }

            // 更新操作按钮
            const actionCell = row.querySelector('td:nth-child(6)');
            if (actionCell) {
                actionCell.innerHTML = `
                <div class="action-buttons">
                    ${getActionButtons(order, statusInfo)}
                </div>
            `;
                bindOrderActionEventsForRow(actionCell);
            }

            // 添加更新动画效果
            row.classList.add('updated');
            setTimeout(() => row.classList.remove('updated'), 1000);
        }
    }

    // 为单行绑定操作事件
    function bindOrderActionEventsForRow(cell) {
        const buttons = cell.querySelectorAll('.action-btn');
        buttons.forEach(btn => {
            const orderId = btn.getAttribute('data-order-id');
            const orderNumber = btn.getAttribute('data-order-number');

            if (btn.classList.contains('btn-view')) {
                btn.addEventListener('click', () => viewOrderDetails(orderId));
            } else if (btn.classList.contains('btn-ship')) {
                btn.addEventListener('click', () => {
                    currentOrderId = orderId;
                    currentOrderNumber = orderNumber;
                    showShipConfirmModal();
                });
            }
            // ... 其他按钮事件绑定
        });
    }

    // 显示状态更新通知
    function showStatusUpdateNotification(order) {
        const notification = document.createElement('div');
        notification.className = 'status-update-notification';
        notification.innerHTML = `
        <div class="notification-content">
            <i class="fas fa-sync-alt me-2"></i>
            <span>订单 ${order.orderNumber} 状态已更新为：${getStatusText(order.status)}</span>
            <button class="btn-close" onclick="this.parentElement.parentElement.remove()"></button>
        </div>
    `;

        const container = document.getElementById('alertContainer');
        if (container) {
            container.appendChild(notification);
            setTimeout(() => notification.remove(), 5000);
        }
    }

    // 获取状态文本
    function getStatusText(status) {
        const statusMap = {
            'pending': '待支付',
            'paid': '已支付',
            'shipped': '已发货',
            'received': '已收货',
            'completed': '已完成',
            'cancelled': '已取消'
        };
        return statusMap[status] || status;
    }

    // 通用API错误处理
    async function handleApiCall(url, options = {}) {
        try {
            const defaultOptions = {
                headers: {
                    'Content-Type': 'application/json',
                    'Accept': 'application/json'
                }
            };

            const mergedOptions = { ...defaultOptions, ...options };

            const response = await fetch(url, mergedOptions);

            // 检查响应状态
            if (!response.ok) {
                if (response.status === 401) {
                    // 未授权，重定向到登录
                    window.location.href = '/login';
                    return null;
                }

                const errorText = await response.text();
                throw new Error(`HTTP ${response.status}: ${errorText}`);
            }

            return await response.json();
        } catch (error) {
            console.error(`API调用失败 (${url}):`, error);
            throw error;
        }
    }

    // 关闭所有打开的模态框
    function closeAllModals() {
        // 关闭所有Bootstrap模态框
        document.querySelectorAll('.modal.show').forEach(modal => {
            const bsModal = bootstrap.Modal.getInstance(modal);
            if (bsModal) {
                bsModal.hide();
            }
        });

        // 清理模态框背景
        document.querySelectorAll('.modal-backdrop').forEach(el => el.remove());
        document.body.classList.remove('modal-open');
        document.body.style.overflow = '';
        document.body.style.paddingRight = '';
    }
});