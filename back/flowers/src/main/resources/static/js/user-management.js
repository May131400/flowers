// static/js/user-management.js

let currentPage = 1;
const pageSize = 5;
let allUsers = [];
let filteredUsers = [];
let totalPages = 1;
let totalCount = 0;

// 添加一个标志来追踪是否正在初始化
let isInitializing = false;

$(document).ready(function () {
    try {
        // 初始化页面
        initPage();

        // 添加调试：检查选择器状态
        setTimeout(() => {
            console.log('🔍 调试信息 - 选择器状态:');
            console.log('添加用户省份选择器:', $('#province')[0]);
            console.log('添加用户城市选择器:', $('#city')[0]);
            console.log('添加用户区县选择器:', $('#district')[0]);
            console.log('编辑用户省份选择器:', $('#editProvince')[0]);
            console.log('编辑用户城市选择器:', $('#editCity')[0]);
            console.log('编辑用户区县选择器:', $('#editDistrict')[0]);
        }, 3000);

        // 事件监听器
        $(document).on('click', '.edit-btn', function () {
            const userId = $(this).data('user-id');
            editUser(userId);
        });

        $(document).on('click', '.view-btn', function () {
            const userId = $(this).data('user-id');
            viewUserDetails(userId);
        });

        $(document).on('click', '.status-btn', function () {
            const userId = $(this).data('user-id');
            const currentStatus = $(this).data('current-status');
            toggleUserStatus(userId, currentStatus);
        });

        $(document).on('click', '.delete-btn', function () {
            const userId = $(this).data('user-id');
            const username = $(this).data('username');
            deleteUser(userId, username);
        });

        // 查看密码按钮
        $(document).on('click', '.view-password-btn', function () {
            const password = $(this).data('password');
            const button = $(this);
            const mask = button.siblings('.password-mask');

            if (mask.text() === '••••••') {
                mask.text(password);
                button.html('<i class="fas fa-eye-slash"></i>');
                button.attr('title', '隐藏密码');

                // 3秒后自动隐藏
                setTimeout(() => {
                    mask.text('••••••');
                    button.html('<i class="fas fa-eye"></i>');
                    button.attr('title', '查看密码');
                }, 3000);
            } else {
                mask.text('••••••');
                button.html('<i class="fas fa-eye"></i>');
                button.attr('title', '查看密码');
            }
        });

        // 头像上传相关事件
        $('#clearAvatarBtn').on('click', function () {
            useDefaultAvatar('#avatarPreview', '#avatarInput');
        });

        $('#useDefaultAvatarBtn').on('click', function () {
            useDefaultAvatar('#editAvatarPreview', '#editAvatarInput');
        });

        // 头像预览
        $('#avatarInput').on('change', function (e) {
            const file = this.files[0];
            if (file) {
                previewAvatar(this, '#avatarPreview');
                // 清除默认头像标记
                $('#addUserModal').removeData('use-default-avatar');
            }
        });

        $('#editAvatarInput').on('change', function (e) {
            const file = this.files[0];
            if (file) {
                previewAvatar(this, '#editAvatarPreview');
                // 清除默认头像标记
                $('#editUserModal').removeData('use-default-avatar');
            }
        });

        // 应用筛选按钮
        $('#applyFiltersBtn').on('click', applyFilters);
        // 重置筛选按钮
        $('#resetFiltersBtn').on('click', resetFilters);
        // 搜索按钮
        $('#searchBtn').on('click', applyFilters);
        // 搜索框回车事件
        $('#searchFilter').on('keypress', function (e) {
            if (e.which === 13) {
                applyFilters();
            }
        });

        // 角色和状态筛选器变化时自动应用筛选
        $('#roleFilter, #statusFilter').on('change', applyFilters);

        // 保存用户按钮
        $('#saveUserBtn').on('click', createUser);

        // 更新用户按钮
        $('#updateUserBtn').on('click', updateUser);

        // 切换编辑密码显示
        $('#toggleEditPassword').on('click', function () {
            const passwordField = $('#editPassword');
            const icon = $(this).find('i');

            if (passwordField.attr('type') === 'password') {
                passwordField.attr('type', 'text');
                icon.removeClass('fa-eye').addClass('fa-eye-slash');
            } else {
                passwordField.attr('type', 'password');
                icon.removeClass('fa-eye-slash').addClass('fa-eye');
            }
        });

        // 查看详情页面密码切换
        $('#viewPasswordToggle').on('click', function () {
            const passwordSpan = $('#viewPassword');
            const button = $(this);

            if (passwordSpan.hasClass('password-mask')) {
                const realPassword = passwordSpan.data('real-password');
                passwordSpan.text(realPassword || '无密码').removeClass('password-mask');
                button.html('<i class="fas fa-eye-slash"></i> 隐藏');

                // 3秒后自动隐藏
                setTimeout(() => {
                    passwordSpan.text('••••••').addClass('password-mask');
                    button.html('<i class="fas fa-eye"></i> 查看');
                }, 3000);
            } else {
                passwordSpan.text('••••••').addClass('password-mask');
                button.html('<i class="fas fa-eye"></i> 查看');
            }
        });

        // 从详情页面编辑用户
        $('#editFromViewBtn').on('click', function () {
            const userId = $('#viewUserModal').data('current-user-id');
            if (userId) {
                $('#viewUserModal').modal('hide');
                // 延迟一下确保模态框完全关闭
                setTimeout(() => {
                    editUser(userId);
                }, 300);
            }
        });

        // 手机号实时验证
        $('#phone, #editPhone').on('blur', function () {
            const phone = $(this).val();
            if (phone && !isValidPhone(phone)) {
                $(this).addClass('is-invalid');
                showMessage('请输入有效的11位手机号码', 'error');
            } else {
                $(this).removeClass('is-invalid');
            }
        });

        // 模态框关闭时重置验证状态和表单
        $('#addUserModal').on('hidden.bs.modal', function () {
            $(this).find('.is-invalid').removeClass('is-invalid');
            $('#addUserForm')[0].reset();
            $('#avatarPreview').attr('src', '/images/default-avatar.jpg');
            $('#avatarInput').val('');
            $('#province, #city, #district').val('');
            // 重置默认头像标记
            $(this).removeData('use-default-avatar');
        });

        $('#editUserModal').on('hidden.bs.modal', function () {
            $(this).find('.is-invalid').removeClass('is-invalid');
            // 重置默认头像标记
            $(this).removeData('use-default-avatar');
            $(this).removeData('default-avatar-url');
        });

        // 当重新打开编辑模态框时，重置标记
        $('#editUserModal').on('show.bs.modal', function () {
            $(this).removeData('use-default-avatar');
            $(this).removeData('default-avatar-url');
        });

        // 分页点击事件
        $(document).on('click', '.page-link', function (e) {
            e.preventDefault();
            const page = parseInt($(this).data('page'));
            if (page && page !== currentPage) {
                currentPage = page;
                fetchUsers(currentPage);
            }
        });

    } catch (error) {
        console.error('初始化错误:', error);
        showMessage('页面初始化失败: ' + error.message, 'error');
    }
});

// 使用默认头像
function useDefaultAvatar(previewSelector, inputSelector) {
    const defaultAvatarUrl = '/images/default-avatar.jpg';

    console.log('切换为默认头像');

    // 更新预览
    $(previewSelector).attr('src', defaultAvatarUrl + '?t=' + Date.now());

    // 清空文件输入
    $(inputSelector).val('');

    // 🔥 关键：存储默认头像标记
    // 对于编辑模态框
    if (previewSelector === '#editAvatarPreview') {
        // 设置一个特殊标记，表示要使用默认头像
        $('#editUserModal').data('use-default-avatar', true);
        $('#editUserModal').data('default-avatar-url', defaultAvatarUrl);
        console.log('编辑模态框：标记为使用默认头像');
    }

    // 对于添加模态框
    if (previewSelector === '#avatarPreview') {
        $('#addUserModal').data('use-default-avatar', true);
        console.log('添加模态框：标记为使用默认头像');
    }

    showMessage('已切换到默认头像', 'info');
}

// 头像预览功能
function previewAvatar(input, previewSelector) {
    const file = input.files[0];
    if (!file) return;

    // 检查文件类型
    const validTypes = ['image/jpeg', 'image/jpg', 'image/png', 'image/gif'];
    if (!validTypes.includes(file.type)) {
        showMessage('请选择图片文件（JPG, PNG, GIF）', 'error');
        $(input).val('');
        return;
    }

    // 检查文件大小（2MB）
    if (file.size > 2 * 1024 * 1024) {
        showMessage('图片大小不能超过2MB', 'error');
        $(input).val('');
        return;
    }

    const reader = new FileReader();
    reader.onload = function (e) {
        $(previewSelector).attr('src', e.target.result);
    };
    reader.readAsDataURL(file);
}

// 在页面初始化时调用
function initPage() {
    console.log('🚀 开始初始化页面');

    // 从服务器获取用户数据
    fetchUsers(1);

    // 初始化省市区选择器
    console.log('🔧 初始化省市区选择器...');
    initRegionSelectors();

    console.log('✅ 页面初始化完成');
}

// 初始化省市区选择器
function initRegionSelectors() {
    console.log('🔧 初始化省市区选择器...');

    // 标记为初始化中
    isInitializing = true;

    // 加载添加用户的省市区选择器
    loadProvinces('#province', '#city', '#district', '添加用户');

    // 延迟加载编辑模态框的选择器
    setTimeout(() => {
        loadProvinces('#editProvince', '#editCity', '#editDistrict', '编辑用户');

        // 初始化完成后取消标记
        setTimeout(() => {
            isInitializing = false;
            console.log('✅ 省市区选择器初始化完成，isInitializing = false');
        }, 2000);
    }, 1000);
}

// 加载省份数据并初始化选择器
function loadProvinces(provinceId, cityId, districtId, context) {
    console.log(`📌 ${context} - 加载省份数据`, provinceId, cityId, districtId);

    const provinceSelect = $(provinceId);
    const citySelect = $(cityId);
    const districtSelect = $(districtId);

    if (provinceSelect.length === 0) {
        console.error(`${context} - 找不到省份选择器:`, provinceId);
        return;
    }

    // 清空并初始化选择器
    provinceSelect.empty().append('<option value="">请选择省份</option>');
    citySelect.empty().append('<option value="">请选择城市</option>').prop('disabled', true);
    districtSelect.empty().append('<option value="">请选择区县</option>').prop('disabled', true);

    // 加载省份数据 - 使用正确的API路径
    $.ajax({
        url: '/user/address/regions/provinces', // 修改这里！！！
        type: 'GET',
        success: function (result) {
            console.log(`${context} - 省份API响应:`, result);

            if (result.success && result.data && Array.isArray(result.data)) {
                // 添加省份选项
                result.data.forEach(province => {
                    if (province.name && province.name.trim() !== '') {
                        const option = document.createElement('option');
                        option.value = province.code || province.name;
                        option.textContent = province.name;
                        // 🔥 关键：确保 data-code 和 data-name 属性被设置
                        option.setAttribute('data-code', province.code || province.name);
                        option.setAttribute('data-name', province.name);
                        provinceSelect.append(option);
                        console.log(`添加省份: ${province.name} (${province.code})`);
                    }
                });

                console.log(`✅ ${context} - 成功添加 ${result.data.length} 个省份`);

                // 为省份选择器绑定事件
                provinceSelect.off('change').on('change', function () {
                    if (isInitializing) {
                        console.log(`🛑 ${context} - 初始化阶段，阻止省份change事件`);
                        return;
                    }

                    const selectedOption = $(this).find('option:selected');
                    // 🔥 关键：使用 .data() 方法获取 data-* 属性
                    const provinceCode = selectedOption.data('code') || selectedOption.val();
                    const provinceName = selectedOption.data('name') || selectedOption.text();

                    console.log(`${context} - 省份选择变化:`, {
                        code: provinceCode,
                        name: provinceName,
                        selectedValue: $(this).val()
                    });

                    // 清空并禁用城市和区县
                    citySelect.empty().append('<option value="">请选择城市</option>').prop('disabled', true);
                    districtSelect.empty().append('<option value="">请选择区县</option>').prop('disabled', true);

                    if (provinceCode && provinceCode !== '') {
                        // 加载城市数据
                        loadCities(provinceCode, cityId, districtId, context);
                    } else {
                        console.warn(`${context} - 未选择省份，无法加载城市数据`);
                    }
                });

                console.log(`✅ ${context} - 省份选择器事件绑定完成`);
            } else {
                console.error(`${context} - 省份数据格式不正确`);
                showMessage('省份数据格式错误', 'warning');
            }
        },
        error: function (xhr, status, error) {
            console.error(`${context} - 加载省份数据失败:`, error);
            showMessage(`加载省份数据失败: ${error}`, 'warning');
        }
    });
}

// 加载城市数据
function loadCities(provinceCode, cityId, districtId, context) {
    console.log(`${context} - 加载城市数据，省份编码:`, provinceCode);

    const citySelect = $(cityId);
    const districtSelect = $(districtId);

    citySelect.empty().append('<option value="">加载中...</option>').prop('disabled', true);

    $.ajax({
        // 使用正确的API路径和参数格式
        url: `/user/address/regions/cities?provinceCode=${encodeURIComponent(provinceCode)}`, // 修改这里！！！
        type: 'GET',
        success: function (result) {
            console.log(`${context} - 城市API响应:`, result);

            citySelect.empty().append('<option value="">请选择城市</option>');

            if (result.success && result.data && result.data.length > 0) {
                // 添加城市选项
                result.data.forEach(city => {
                    if (city.name && city.name.trim() !== '') {
                        const option = document.createElement('option');
                        option.value = city.code || city.name;
                        option.textContent = city.name;
                        // 🔥 关键：设置 data-* 属性
                        option.setAttribute('data-code', city.code || city.name);
                        option.setAttribute('data-name', city.name);
                        citySelect.append(option);
                    }
                });
                citySelect.prop('disabled', false);
                console.log(`✅ ${context} - 成功加载城市数据: ${result.data.length}个城市`);

                // 为城市选择器绑定事件
                citySelect.off('change').on('change', function () {
                    if (isInitializing) {
                        console.log(`🛑 ${context} - 初始化阶段，阻止城市change事件`);
                        return;
                    }

                    const selectedOption = $(this).find('option:selected');
                    const cityCode = selectedOption.data('code') || selectedOption.val();
                    const cityName = selectedOption.data('name') || selectedOption.text();

                    console.log(`${context} - 城市选择变化:`, {
                        code: cityCode,
                        name: cityName
                    });

                    // 清空并禁用区县
                    districtSelect.empty().append('<option value="">请选择区县</option>').prop('disabled', true);

                    if (cityCode && cityCode !== '') {
                        // 加载区县数据 - 使用正确的API路径
                        loadDistricts(cityCode, districtId, context);
                    }
                });

                console.log(`✅ ${context} - 城市选择器事件绑定完成`);
            } else {
                citySelect.append('<option value="" disabled>该省份暂无城市数据</option>');
                console.warn(`${context} - 城市数据为空`);
            }
        },
        error: function (xhr, status, error) {
            console.error(`${context} - 加载城市数据失败:`, error);
            citySelect.empty().append('<option value="">请选择城市</option>')
                .append('<option value="" disabled>加载失败，请重试</option>')
                .prop('disabled', false);
        }
    });
}

// 加载区县数据
function loadDistricts(cityCode, districtId, context) {
    console.log(`${context} - 加载区县数据，城市编码:`, cityCode);

    const districtSelect = $(districtId);
    districtSelect.empty().append('<option value="">加载中...</option>').prop('disabled', true);

    $.ajax({
        // 使用正确的API路径和参数格式
        url: `/user/address/regions/districts?cityCode=${encodeURIComponent(cityCode)}`, // 修改这里！！！
        type: 'GET',
        success: function (result) {
            console.log(`${context} - 区县API响应:`, result);

            districtSelect.empty().append('<option value="">请选择区县</option>');

            if (result.success && result.data && result.data.length > 0) {
                // 添加区县选项
                result.data.forEach(district => {
                    if (district.name && district.name.trim() !== '') {
                        const option = document.createElement('option');
                        option.value = district.code || district.name; // 使用编码或名称
                        option.textContent = district.name;
                        districtSelect.append(option);
                    }
                });
                districtSelect.prop('disabled', false);
                console.log(`✅ ${context} - 成功加载区县数据: ${result.data.length}个区县`);
            } else {
                districtSelect.append('<option value="" disabled>该城市暂无区县数据</option>');
                console.warn(`${context} - 区县数据为空`);
            }
        },
        error: function (xhr, status, error) {
            console.error(`${context} - 加载区县数据失败:`, error);
            districtSelect.empty().append('<option value="">请选择区县</option>')
                .append('<option value="" disabled>加载失败，请重试</option>')
                .prop('disabled', false);
        }
    });
}

// 省市区填充
function fillRegionSelectorsWithJQuery(user) {
    console.log('🖊️ jQuery填充省市区信息:', user.province, user.city, user.district);

    // 临时禁用初始化标志，以便可以正常触发change事件
    const wasInitializing = isInitializing;
    isInitializing = false;

    try {
        const provinceSelect = $('#editProvince');
        const citySelect = $('#editCity');
        const districtSelect = $('#editDistrict');

        // 🔥 关键：先查找匹配的省份选项
        let foundProvince = false;
        provinceSelect.find('option').each(function() {
            const optionText = $(this).text();
            if (optionText === user.province) {
                $(this).prop('selected', true);
                foundProvince = true;
                console.log('找到并选择省份:', user.province);
                return false; // 退出循环
            }
        });

        if (foundProvince) {
            console.log('省份选择器状态:', provinceSelect.val());

            // 触发省份变化来加载城市
            setTimeout(() => {
                provinceSelect.trigger('change');

                // 等待城市数据加载完成后设置城市
                const checkCityInterval = setInterval(() => {
                    if (citySelect.prop('disabled') === false && citySelect.find('option').length > 1) {
                        clearInterval(checkCityInterval);
                        console.log('城市选项已加载，开始设置城市...');

                        // 查找并选择城市
                        let foundCity = false;
                        citySelect.find('option').each(function() {
                            if ($(this).text() === user.city) {
                                $(this).prop('selected', true);
                                foundCity = true;
                                console.log('找到并选择城市:', user.city);
                                return false;
                            }
                        });

                        if (foundCity) {
                            // 触发城市变化来加载区县
                            setTimeout(() => {
                                citySelect.trigger('change');

                                // 等待区县数据加载完成后设置区县
                                const checkDistrictInterval = setInterval(() => {
                                    if (districtSelect.prop('disabled') === false && districtSelect.find('option').length > 1) {
                                        clearInterval(checkDistrictInterval);
                                        console.log('区县选项已加载，开始设置区县...');

                                        // 查找并选区县
                                        districtSelect.find('option').each(function() {
                                            if ($(this).text() === user.district) {
                                                $(this).prop('selected', true);
                                                console.log('找到并选区县:', user.district);
                                                return false;
                                            }
                                        });
                                    }
                                }, 100);
                            }, 300);
                        } else {
                            console.warn('未找到城市:', user.city);
                        }
                    }
                }, 100);
            }, 200);
        } else {
            console.warn('未找到省份:', user.province);
        }
    } finally {
        // 恢复初始化标志
        isInitializing = wasInitializing;
    }
}

// 实际的填充逻辑
function doFillRegionSelectors(user) {
    console.log('执行省市区填充');

    // 填充省份
    if (user.province) {
        const provinceSelect = $('#editProvince');
        // 查找匹配的省份
        let foundProvince = false;
        provinceSelect.find('option').each(function() {
            if ($(this).text() === user.province) {
                provinceSelect.val($(this).val());
                foundProvince = true;
                console.log('找到省份:', user.province);
                return false; // 退出循环
            }
        });

        if (foundProvince) {
            // 延迟触发省份变化来加载城市
            setTimeout(() => {
                provinceSelect.trigger('change');

                // 延迟设置城市
                setTimeout(() => {
                    if (user.city) {
                        const citySelect = $('#editCity');
                        let foundCity = false;
                        citySelect.find('option').each(function() {
                            if ($(this).text() === user.city) {
                                citySelect.val($(this).val());
                                foundCity = true;
                                console.log('找到城市:', user.city);
                                return false;
                            }
                        });

                        if (foundCity) {
                            // 触发城市变化来加载区县
                            setTimeout(() => {
                                citySelect.trigger('change');

                                // 延迟设置区县
                                setTimeout(() => {
                                    if (user.district) {
                                        const districtSelect = $('#editDistrict');
                                        districtSelect.find('option').each(function() {
                                            if ($(this).text() === user.district) {
                                                districtSelect.val($(this).val());
                                                console.log('找到区县:', user.district);
                                                return false;
                                            }
                                        });
                                    }
                                }, 800);
                            }, 300);
                        }
                    }
                }, 800);
            }, 200);
        }
    }
}

// 创建选项的辅助函数
function createOption(text, value, disabled = false) {
    const option = document.createElement('option');
    option.textContent = text;
    option.value = value;
    option.disabled = disabled;
    return option;
}

// 获取用户数据
function fetchUsers(page = 1, filters = {}) {
    console.log('正在获取用户数据，页码:', page, '筛选条件:', filters);
    showLoading('main-content', '加载中...');

    // 构建查询参数
    const params = new URLSearchParams({
        page: page,
        size: pageSize
    });

    // 添加筛选参数
    const roleFilter = $('#roleFilter').val();
    const statusFilter = $('#statusFilter').val();
    const searchKeyword = $('#searchFilter').val();

    if (searchKeyword && searchKeyword.trim() !== '') {
        params.append('keyword', searchKeyword.trim());
    }
    if (roleFilter && roleFilter !== '') {
        params.append('role', roleFilter);
    }
    if (statusFilter && statusFilter !== '') {
        params.append('status', statusFilter);
    }

    // 如果有传递的筛选参数，优先使用
    if (filters.keyword) {
        params.set('keyword', filters.keyword);
    }
    if (filters.role) {
        params.set('role', filters.role);
    }
    if (filters.status) {
        params.set('status', filters.status);
    }

    console.log('请求参数:', params.toString());

    fetch(`/admin/users/list?${params}`)
        .then(response => {
            if (!response.ok) {
                throw new Error(`网络响应不正常: ${response.status} ${response.statusText}`);
            }
            return response.json();
        })
        .then(result => {
            console.log('API响应数据:', result);

            if (result.success) {
                // 更新分页信息
                currentPage = result.currentPage || page;
                totalPages = result.totalPages || 1;
                totalCount = result.totalCount || 0;

                // 🔥 修复：根据后端API的实际结构获取数据
                let users = [];

                // 方式1：result.users（您的后端返回的是这个）
                if (Array.isArray(result.users)) {
                    users = result.users;
                    console.log('从 result.users 获取数据:', users.length, '条');
                }
                // 方式2：result.data.content（Spring Data JPA 分页格式）
                else if (result.data && Array.isArray(result.data.content)) {
                    users = result.data.content;
                    console.log('从 result.data.content 获取数据:', users.length, '条');
                }
                // 方式3：result.data
                else if (Array.isArray(result.data)) {
                    users = result.data;
                    console.log('从 result.data 获取数据:', users.length, '条');
                }
                // 方式4：result.list
                else if (Array.isArray(result.list)) {
                    users = result.list;
                    console.log('从 result.list 获取数据:', users.length, '条');
                } else {
                    console.error('无法识别的用户数据格式:', result);
                    users = [];
                }

                allUsers = users.filter(user => user != null);
                console.log('加载的用户数据:', allUsers.length, '条');

                // 直接显示数据（服务器端已经筛选过了）
                filteredUsers = allUsers;
                displayUsers();

                // 获取统计信息
                fetchUserStats();
            } else {
                showMessage('获取用户数据失败: ' + (result.message || '未知错误'), 'error');
                allUsers = [];
                filteredUsers = [];
                displayUsers();
            }
        })
        .catch(error => {
            console.error('Error:', error);
            showMessage('获取用户数据失败: ' + error.message, 'error');
            allUsers = [];
            filteredUsers = [];
            displayUsers();
        })
        .finally(() => {
            hideLoading('main-content');
        });
}

// 获取统计信息
function fetchUserStats() {
    fetch('/admin/users/stats')
        .then(response => {
            if (!response.ok) {
                throw new Error('网络响应不正常');
            }
            return response.json();
        })
        .then(result => {
            console.log('统计信息响应:', result);

            if (result.success && result.stats) {
                const stats = result.stats;
                $('#totalUsers').text(stats.totalUsers || '0');
                $('#todayRegistrations').text(stats.todayRegistrations || '0');
                $('#adminUsers').text(stats.adminUsers || '0');
                $('#activeUsers').text(stats.activeUsers || '0');
            } else {
                // 如果统计API失败，使用当前页数据计算
                calculateStatsFromCurrentData();
            }
        })
        .catch(error => {
            console.error('获取统计信息失败:', error);
            // 如果统计API失败，使用当前页数据计算
            calculateStatsFromCurrentData();
        });
}

// 从当前数据计算统计信息
function calculateStatsFromCurrentData() {
    console.log('使用本地数据计算统计信息');

    if (!Array.isArray(allUsers) || allUsers.length === 0) {
        $('#totalUsers').text('0');
        $('#todayRegistrations').text('0');
        $('#adminUsers').text('0');
        $('#activeUsers').text('0');
        return;
    }

    try {
        const totalUsers = totalCount || allUsers.length;

        // 计算今日注册用户
        const today = new Date().toISOString().split('T')[0];
        const todayRegistrations = allUsers.filter(user => {
            if (!user.createdTime) return false;
            try {
                const userDate = new Date(user.createdTime).toISOString().split('T')[0];
                return userDate === today;
            } catch (e) {
                return false;
            }
        }).length;

        // 计算管理员用户
        const adminUsers = allUsers.filter(user => user.role === 'admin').length;

        // 计算启用用户
        const activeUsers = allUsers.filter(user => user.status === 'active').length;

        $('#totalUsers').text(totalUsers || '0');
        $('#todayRegistrations').text(todayRegistrations || '0');
        $('#adminUsers').text(adminUsers || '0');
        $('#activeUsers').text(activeUsers || '0');

        console.log('本地统计计算完成:', {
            totalUsers,
            todayRegistrations,
            adminUsers,
            activeUsers
        });
    } catch (error) {
        console.error('统计信息计算错误:', error);
        $('#totalUsers').text('0');
        $('#todayRegistrations').text('0');
        $('#adminUsers').text('0');
        $('#activeUsers').text('0');
    }
}

// 智能头像路径处理,用户上传的用 /uploads/avatars/，系统预置的用 /avatars/
function normalizeAvatarUrl(avatarUrl, userId) {
    if (!avatarUrl || avatarUrl.trim() === '') {
        return '/images/default-avatar.jpg';
    }

    console.log('处理头像路径:', avatarUrl);

    // 1. 如果已经是完整路径，保持原样
    if (avatarUrl.startsWith('/')) {
        return avatarUrl;
    }

    // 2. 如果是用户上传的文件，应该放在 /uploads/avatars/
    // 可以根据 userId 或其他逻辑判断
    if (userId && isUserUploadedFile(avatarUrl)) {
        return '/uploads/avatars/' + avatarUrl;
    }

    // 3. 默认放在 /avatars/（系统预置文件）
    return '/avatars/' + avatarUrl;
}

// 头像加载函数
function loadUserAvatar(userId, avatarSrc) {
    const imgElement = document.getElementById(`avatar-img-${userId}`);
    if (!imgElement) {
        console.log(`找不到头像元素: avatar-img-${userId}`);
        return;
    }

    console.log(`🔄 开始加载用户 ${userId} 头像`);
    console.log(`原始头像路径: ${avatarSrc}`);

    // 首先标准化路径
    let normalizedSrc = normalizeAvatarUrl(avatarSrc);
    console.log(`标准化后路径: ${normalizedSrc}`);

    // 移除所有查询参数（如果存在）
    if (normalizedSrc.includes('?')) {
        normalizedSrc = normalizedSrc.split('?')[0];
        console.log(`移除参数后: ${normalizedSrc}`);
    }

    const img = new Image();

    img.onload = function () {
        console.log(`✅ 用户 ${userId} 头像加载成功`);
        console.log(`图片尺寸: ${this.width} x ${this.height}`);
        console.log(`图片源: ${this.src}`);

        imgElement.src = this.src;
        imgElement.onerror = null;
        imgElement.alt = `用户${userId}头像`;
        imgElement.style.opacity = '1';
    };

    img.onerror = function () {
        console.error(`❌ 用户 ${userId} 头像加载失败`);
        console.error(`失败URL: ${this.src}`);

        // 🔥 关键：如果是 /uploads/avatars/ 路径失败，尝试 /avatars/ 路径
        if (this.src.includes('/uploads/avatars/')) {
            const fallbackUrl = this.src.replace('/uploads/avatars/', '/avatars/');
            console.log(`尝试备用路径: ${fallbackUrl}`);

            const fallbackImg = new Image();
            fallbackImg.onload = function () {
                console.log(`✅ 备用路径加载成功: ${fallbackUrl}`);
                imgElement.src = this.src;
                imgElement.style.opacity = '1';
            };
            fallbackImg.onerror = function () {
                console.log(`❌ 备用路径也失败，使用默认头像`);
                imgElement.src = '/images/default-avatar.jpg?v=' + Date.now();
                imgElement.style.opacity = '1';
            };
            fallbackImg.src = fallbackUrl;
        } else {
            console.log(`使用默认头像作为回退`);
            imgElement.src = '/images/default-avatar.jpg?v=' + Date.now();
            imgElement.style.opacity = '1';
        }
    };

    // 添加时间戳避免缓存
    const timestamp = Date.now();
    const separator = normalizedSrc.includes('?') ? '&' : '?';
    const testSrc = normalizedSrc + separator + 't=' + timestamp;

    console.log(`最终尝试加载的URL: ${testSrc}`);
    console.log('---');

    img.src = testSrc;
}

// 显示用户数据
function displayUsers() {
    const tbody = $('#usersTable tbody');
    tbody.empty();

    if (filteredUsers.length === 0) {
        tbody.append(`
            <tr>
                <td colspan="9" class="text-center text-muted py-4">
                    <i class="fas fa-users fa-2x mb-2 d-block"></i>
                    暂无用户数据
                </td>
            </tr>
        `);
    } else {
        console.log('开始显示用户数据，数量:', filteredUsers.length);

        filteredUsers.forEach((user, index) => {
            // 确保用户不为 null 且有基本属性
            if (!user || user.id == null) {
                console.warn('跳过无效用户:', user);
                return;
            }

            // 使用安全访问
            const safeUser = {
                id: user.id || 'N/A',
                username: user.username || '未知用户',
                password: user.password || '',
                email: user.email || '未设置',
                phone: user.phone || '未设置',
                address: user.address || '未设置',
                avatar: user.avatar || '/images/default-avatar.jpg',
                role: user.role || 'user',
                status: user.status || 'active',
                createdTime: user.createdTime || new Date().toISOString()
            };

            // 标准化头像URL
            const normalizedAvatar = normalizeAvatarUrl(safeUser.avatar);

            // 添加时间戳避免浏览器缓存
            const timestamp = Date.now();
            const avatarSrc = normalizedAvatar + '?t=' + timestamp;

            console.log(`用户 ${index + 1}: ID=${safeUser.id}, 用户名=${safeUser.username}, 头像=${normalizedAvatar}`);

            const row = `
                <tr data-user-id="${safeUser.id}">
                    <td>${safeUser.id}</td>
                    <td>
                        <div class="d-flex align-items-center">
                            <img id="avatar-img-${safeUser.id}" 
                                 class="rounded-circle me-2" width="28" height="28" alt="头像"
                                 data-src="${normalizedAvatar}"
                                 src="/images/loading.gif"> <!-- 先显示加载动画 -->
                            <div>
                                <div class="fw-bold small">${safeUser.username}</div>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div class="password-field">
                            <span class="password-mask">••••••</span>
                            <button class="btn btn-sm btn-outline-secondary view-password-btn" 
                                    data-password="${safeUser.password}"
                                    title="查看密码">
                                <i class="fas fa-eye"></i>
                            </button>
                        </div>
                    </td>
                    <td class="small text-truncate" style="max-width: 180px;" title="${safeUser.email}">${safeUser.email}</td>
                    <td class="small">${safeUser.phone}</td>
                    <td>
                        <span class="${safeUser.role === 'admin' ? 'badge-admin' : 'badge-user'} small">
                            ${safeUser.role === 'admin' ? '管理员' : '普通用户'}
                        </span>
                    </td>
                    <td class="small">${formatDateTime(safeUser.createdTime)}</td>
                    <td>
                        <button class="btn btn-sm status-btn ${safeUser.status === 'active' ? 'btn-success' : 'btn-danger'}"
                                data-user-id="${safeUser.id}" 
                                data-current-status="${safeUser.status}">
                            ${safeUser.status === 'active' ? '启用' : '禁用'}
                        </button>
                    </td>
                    <td>
                        <div class="btn-group btn-group-sm" role="group">
                            <button class="btn btn-outline-primary action-btn edit-btn"
                                    data-user-id="${safeUser.id}" title="编辑用户">
                                <i class="fas fa-edit"></i>
                            </button>
                            <button class="btn btn-outline-info action-btn view-btn"
                                    data-user-id="${safeUser.id}" title="查看详情">
                                <i class="fas fa-eye"></i>
                            </button>
                            <button class="btn btn-outline-danger action-btn delete-btn"
                                    data-user-id="${safeUser.id}" 
                                    data-username="${safeUser.username}"
                                    title="删除用户">
                                <i class="fas fa-trash"></i>
                            </button>
                        </div>
                    </td>
                </tr>
            `;
            tbody.append(row);
            // 异步加载头像
            loadUserAvatar(safeUser.id, normalizedAvatar);
        });

        console.log('用户数据显示完成');
    }

    // 更新分页信息和记录显示
    const startRecord = totalCount > 0 ? ((currentPage - 1) * pageSize + 1) : 0;
    const endRecord = Math.min(currentPage * pageSize, totalCount);

    $('#startRecord').text(startRecord);
    $('#endRecord').text(endRecord);
    $('#totalRecords').text(totalCount);

    updatePagination();
}

// 筛选函数
function applyFilters() {
    console.log('应用筛选条件...');

    const roleFilter = $('#roleFilter').val();
    const statusFilter = $('#statusFilter').val();
    const searchKeyword = $('#searchFilter').val();

    // 重置到第一页
    currentPage = 1;

    // 直接调用 fetchUsers，它会处理所有筛选参数
    fetchUsers(currentPage, {
        keyword: searchKeyword,
        role: roleFilter,
        status: statusFilter
    });
}

// 重置筛选
function resetFilters() {
    console.log('重置筛选条件');
    $('#roleFilter').val('');
    $('#statusFilter').val('');
    $('#searchFilter').val('');

    // 重新加载第一页数据
    currentPage = 1;
    fetchUsers(1);
}

// 查看用户详情
function viewUserDetails(userId) {
    console.log('查看用户详情:', userId);

    showLoading('viewUserModal', '加载中...');

    fetch(`/admin/users/${userId}`)
        .then(response => {
            if (!response.ok) {
                throw new Error('获取用户详情失败');
            }
            return response.json();
        })
        .then(user => {
            console.log('查看用户详情数据:', user);

            // 填充详情信息
            $('#viewUserId').text(user.id || 'N/A');
            $('#viewAccount').text(user.username || '未知账号');
            $('#viewUsername').text(user.username || '未知用户');
            $('#viewEmail').text(user.email || '未设置');
            $('#viewPhone').text(user.phone || '未设置');

            // 使用后端返回的中文名称显示地区
            let regionParts = [];
            if (user.province && user.province.trim() !== '') {
                regionParts.push(user.province);
            }
            if (user.city && user.city.trim() !== '') {
                regionParts.push(user.city);
            }
            if (user.district && user.district.trim() !== '') {
                regionParts.push(user.district);
            }

            const regionText = regionParts.join(' ') || '未设置';
            $('#viewRegion').text(regionText);
            $('#viewDetailAddress').text(user.address || '未设置');

            $('#viewCreatedTime').text(formatDateTime(user.createdTime));
            $('#viewUpdatedTime').text(formatDateTime(user.updatedTime));

            // 标准化头像路径
            let avatarUrl = normalizeAvatarUrl(user.avatar);
            const avatar = $('#viewAvatar');
            avatar.attr('src', avatarUrl + '?t=' + Date.now());

            // 设置角色徽章
            const roleBadge = $('#viewRole');
            roleBadge.text(user.role === 'admin' ? '管理员' : '普通用户');
            roleBadge.removeClass().addClass(user.role === 'admin' ? 'badge-admin' : 'badge-user');

            // 设置状态徽章
            const statusBadge = $('#viewStatus');
            statusBadge.text(user.status === 'active' ? '启用' : '禁用');
            statusBadge.removeClass().addClass(user.status === 'active' ? 'badge bg-success' : 'badge bg-danger');

            // 设置密码（隐藏）
            const passwordSpan = $('#viewPassword');
            passwordSpan.text('••••••').addClass('password-mask');
            passwordSpan.data('real-password', user.password || '');

            // 存储当前查看的用户ID，用于编辑按钮
            $('#viewUserModal').data('current-user-id', userId);

            hideLoading('viewUserModal', '');

            // 显示详情模态框
            $('#viewUserModal').modal('show');
        })
        .catch(error => {
            console.error('Error:', error);
            hideLoading('viewUserModal', '');
            showMessage('获取用户详情失败: ' + error.message, 'error');
        });
}

// 修复创建用户时的省市区获取
function createUser() {
    // 使用jQuery正确获取省市区值
    const provinceText = $('#province option:selected').text();
    const cityText = $('#city option:selected').text();
    const districtText = $('#district option:selected').text();
    const detailAddress = $('#detailAddress').val() || '';

    console.log('省市区选择:', {
        province: provinceText,
        city: cityText,
        district: districtText,
        detailAddress: detailAddress
    });

    // 创建 JSON 对象
    const userData = {
        username: $('#username').val(),
        password: $('#password').val(),
        email: $('#email').val(),
        phone: $('#phone').val(),
        province: provinceText !== '请选择省份' ? provinceText : '',
        city: cityText !== '请选择城市' ? cityText : '',
        district: districtText !== '请选择区县' ? districtText : '',
        address: detailAddress,
        role: $('#role').val(),
        status: $('#status').val(),
        avatar: '/images/default-avatar.jpg'
    };

    console.log('发送的创建数据:', userData);

    // 🔥 检查是否要使用默认头像
    const useDefaultAvatar = $('#addUserModal').data('use-default-avatar');
    if (useDefaultAvatar) {
        userData.avatar = '/images/default-avatar.jpg';
        console.log('创建用户：使用默认头像');
        $('#addUserModal').removeData('use-default-avatar');
    }

    // 表单验证
    if (!validateForm(userData)) {
        return;
    }

    // 检查是否有头像文件
    const avatarFile = $('#avatarInput')[0].files[0];
    if (avatarFile) {
        console.log('检测到头像文件，开始上传:', avatarFile.name);

        showLoading('saveUserBtn', '上传头像中...');

        // 使用原始文件名加时间戳避免冲突
        const originalFileName = avatarFile.name;
        const fileExtension = originalFileName.substring(originalFileName.lastIndexOf('.'));
        const timestamp = Date.now();
        const targetFilename = originalFileName.replace(fileExtension, '') + '_' + timestamp + fileExtension;

        const uploadFormData = new FormData();
        uploadFormData.append('avatar', avatarFile);
        uploadFormData.append('preserveOriginalName', 'true');
        uploadFormData.append('targetFilename', targetFilename);

        fetch('/admin/upload/avatar', {
            method: 'POST',
            body: uploadFormData
        })
            .then(response => response.json())
            .then(data => {
                if (data.success) {
                    console.log('头像上传成功，路径:', data.filePath);
                    userData.avatar = data.filePath; // 使用上传的图片路径
                    sendCreateRequest(userData);
                } else {
                    hideLoading('saveUserBtn', '保存');
                    showMessage('头像上传失败，使用默认头像: ' + data.message, 'warning');
                    // 上传失败时使用默认头像，但继续创建用户
                    userData.avatar = '/images/default-avatar.jpg';
                    sendCreateRequest(userData);
                }
            })
            .catch(error => {
                hideLoading('saveUserBtn', '保存');
                console.error('头像上传失败:', error);
                showMessage('头像上传失败，使用默认头像', 'warning');
                // 上传失败时使用默认头像，但继续创建用户
                userData.avatar = '/images/default-avatar.jpg';
                sendCreateRequest(userData);
            });
    } else {
        // 如果没有头像，使用默认头像
        console.log('未选择头像，使用默认头像发送请求');
        userData.avatar = '/images/default-avatar.jpg';
        sendCreateRequest(userData);
    }
}

// 编辑用户
function editUser(userId) {
    console.log('开始编辑用户:', userId);

    fetch(`/admin/users/${userId}`)
        .then(response => response.json())
        .then(user => {
            console.log('获取到的用户数据:', user);

            // 填充用户基本信息到编辑表单
            $('#editUserId').val(user.id);
            $('#editUsername').val(user.username);
            $('#editEmail').val(user.email);
            $('#editPhone').val(user.phone);
            $('#editDetailAddress').val(user.address);
            $('#editRole').val(user.role);
            $('#editStatus').val(user.status);
            $('#originalAvatar').val(user.avatar || '/images/default-avatar.jpg');

            // 设置头像预览
            let avatarUrl = normalizeAvatarUrl(user.avatar);
            $('#editAvatarPreview').attr('src', avatarUrl + '?t=' + Date.now());

            // 填充省市区信息
            setTimeout(() => {
                fillRegionSelectorsWithJQuery(user);
            }, 500);

            // 显示编辑模态框
            $('#editUserModal').modal('show');
        })
        .catch(error => {
            console.error('Error:', error);
            showMessage('获取用户信息失败: ' + error.message, 'error');
        });
}

// 更新用户
function updateUser() {
    const userId = $('#editUserId').val();

    // 创建 JSON 对象
    const formData = {
        id: parseInt(userId),
        username: $('#editUsername').val(),
        email: $('#editEmail').val(),
        phone: $('#editPhone').val(),
        province: $('#editProvince option:selected').text(),
        city: $('#editCity option:selected').text(),
        district: $('#editDistrict option:selected').text(),
        address: $('#editDetailAddress').val(),
        role: $('#editRole').val(),
        status: $('#editStatus').val()
    };

    // 如果有新密码，添加到表单数据
    const newPassword = $('#editPassword').val();
    if (newPassword && newPassword.trim() !== '') {
        formData.password = newPassword;
    }

    console.log('准备更新用户数据:', formData);

    // 检查是否有新头像文件
    const avatarFile = $('#editAvatarInput')[0].files[0];
    const originalAvatar = $('#originalAvatar').val();

    // 🔥 关键：检查是否要使用默认头像
    const useDefaultAvatar = $('#editUserModal').data('use-default-avatar');
    const defaultAvatarUrl = $('#editUserModal').data('default-avatar-url');

    console.log('使用默认头像标记:', useDefaultAvatar);
    console.log('默认头像URL:', defaultAvatarUrl);

    if (useDefaultAvatar) {
        // 用户选择了使用默认头像
        console.log('🔵 使用默认头像');
        formData.avatar = defaultAvatarUrl || '/images/default-avatar.jpg';
        sendUpdateRequest(userId, formData);

        // 重置标记
        $('#editUserModal').removeData('use-default-avatar');
        $('#editUserModal').removeData('default-avatar-url');

    } else if (avatarFile) {
        // 上传新头像
        console.log('检测到新头像文件:', avatarFile.name);

        showLoading('updateUserBtn', '上传中...');

        // 直接使用原始文件名
        const originalFileName = avatarFile.name;

        // 确保是常见图片格式
        let filename = originalFileName.toLowerCase();
        if (!filename.match(/\.(jpg|jpeg|png|gif|webp|bmp|svg)$/)) {
            filename += '.jpg';
        }

        console.log('新头像文件名:', filename);

        // 上传文件
        const uploadFormData = new FormData();
        uploadFormData.append('avatar', avatarFile);
        uploadFormData.append('userId', userId);
        uploadFormData.append('targetFilename', filename); // 指定目标文件名

        fetch('/admin/upload/avatar', {
            method: 'POST',
            body: uploadFormData
        })
            .then(response => response.json())
            .then(data => {
                if (data.success) {
                    // 使用后端返回的正确文件路径
                    const avatarPath = data.filePath;
                    formData.avatar = avatarPath; // 更新为上传成功的路径
                    console.log('文件上传成功，路径:', avatarPath);

                    // 文件上传成功，现在更新用户数据
                    sendUpdateRequest(userId, formData);
                } else {
                    // 文件上传失败，使用默认头像作为回退
                    hideLoading('updateUserBtn', '保存更改');
                    console.warn('头像上传失败，使用默认头像');
                    formData.avatar = '/images/default-avatar.jpg';
                    sendUpdateRequest(userId, formData);
                }
            })
            .catch(error => {
                hideLoading('updateUserBtn', '保存更改');
                console.error('上传失败:', error);
                showMessage('上传失败，使用默认头像', 'warning');
                formData.avatar = '/images/default-avatar.jpg';
                sendUpdateRequest(userId, formData);
            });
    } else {
        // 如果没有新头像，检查原始头像
        console.log('未选择新头像，检查原始头像');

        // 确保原始头像路径不为空且不是默认头像
        if (originalAvatar && !originalAvatar.includes('default-avatar')) {
            formData.avatar = normalizeAvatarUrl(originalAvatar);
            console.log('使用原始头像:', formData.avatar);
        } else {
            // 如果是默认头像或没有头像，使用默认头像
            formData.avatar = '/images/default-avatar.jpg';
            console.log('使用默认头像（原始为空或默认）:', formData.avatar);
        }

        sendUpdateRequest(userId, formData);
    }
}

// 发送更新请求
function sendUpdateRequest(userId, formData) {
    console.log('发送的更新数据:', formData);
    console.log('头像字段是否存在:', 'avatar' in formData);
    console.log('头像字段值:', formData.avatar);

    // 表单验证
    if (!validateUpdateForm(formData)) {
        hideLoading('updateUserBtn', '保存更改');
        return;
    }

    // 确保头像字段存在且不为空
    if (!formData.avatar || formData.avatar.trim() === '') {
        formData.avatar = '/avatars/1.jpg';
        console.log('头像字段为空，设置为默认:', formData.avatar);
    }

    fetch(`/admin/users/${userId}`, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify(formData)
    })
        .then(response => {
            console.log('更新响应状态:', response.status);
            if (!response.ok) {
                throw new Error('网络请求失败: ' + response.status);
            }
            return response.json();
        })
        .then(data => {
            hideLoading('updateUserBtn', '保存更改');
            console.log('更新响应数据:', data);

            if (data.success) {
                showMessage('用户更新成功', 'success');

                // 移除所有参数，只传递基础URL
                let cleanAvatarUrl = formData.avatar;
                if (cleanAvatarUrl && cleanAvatarUrl.includes('?')) {
                    cleanAvatarUrl = cleanAvatarUrl.split('?')[0];
                }

                console.log('更新后的头像URL:', cleanAvatarUrl);

                // 立即更新表格中的头像显示
                updateTableAvatar(userId, cleanAvatarUrl);

                // 如果正在查看该用户详情，也更新详情页面
                updateDetailAvatar(userId, cleanAvatarUrl);

                $('#editUserModal').modal('hide');

                // 延迟500ms重新加载数据
                setTimeout(() => {
                    fetchUsers(currentPage);
                }, 500);
            } else {
                showMessage('更新失败: ' + data.message, 'error');
            }
        })
        .catch(error => {
            console.error('Error:', error);
            hideLoading('updateUserBtn', '保存更改');
            showMessage('更新失败，请重试: ' + error.message, 'error');
        });
}

// 立即更新表格中的头像显示
function updateTableAvatar(userId, avatarUrl) {
    console.log('立即更新表格中的头像显示:', userId, avatarUrl);

    // 首先标准化URL（移除可能重复的参数）
    let normalizedUrl = normalizeAvatarUrl(avatarUrl);

    // 移除所有查询参数，只保留基础URL
    if (normalizedUrl.includes('?')) {
        normalizedUrl = normalizedUrl.split('?')[0];
    }

    console.log('标准化后的URL:', normalizedUrl);

    // 直接更新图片源
    const imgElement = $(`#avatar-img-${userId}`);
    if (imgElement.length) {
        // 添加唯一的时间戳参数，避免浏览器缓存
        const timestamp = Date.now();
        const newSrc = normalizedUrl + '?v=' + timestamp;

        console.log('最终图片URL:', newSrc);

        // 直接设置图片源
        imgElement.attr('src', newSrc);

        // 同时更新详情页面（如果需要）
        updateDetailAvatar(userId, normalizedUrl);

        console.log('✅ 表格头像已更新');
    } else {
        console.warn(`找不到用户 ${userId} 的头像元素`);
    }
}

// 更新详情页面的头像显示
function updateDetailAvatar(userId, avatarUrl) {
    // 如果当前正在查看该用户的详情，更新详情页面的头像
    const currentViewUserId = $('#viewUserModal').data('current-user-id');
    if (currentViewUserId && currentViewUserId == userId) {
        let normalizedUrl = normalizeAvatarUrl(avatarUrl);
        if (normalizedUrl.includes('?')) {
            normalizedUrl = normalizedUrl.split('?')[0];
        }
        $('#viewAvatar').attr('src', normalizedUrl + '?v=' + Date.now());
        console.log('✅ 详情页面头像已更新');
    }
}

// 发送创建请求
function sendCreateRequest(formData) {
    // 表单验证
    if (!validateForm(formData)) {
        return;
    }

    showLoading('saveUserBtn', '创建中...');

    fetch('/admin/users', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',  // 关键：指定为 JSON 格式
        },
        body: JSON.stringify(formData)
    })
        .then(response => response.json())
        .then(data => {
            hideLoading('saveUserBtn', '保存');
            if (data.success) {
                showMessage('用户创建成功', 'success');
                $('#addUserModal').modal('hide');
                $('#addUserForm')[0].reset();
                $('#avatarPreview').attr('src', '/images/default-avatar.jpg');
                $('#avatarInput').val('');
                $('#province, #city, #district').val('');
                // 重新加载用户数据
                fetchUsers(1);
            } else {
                showMessage('创建失败: ' + (data.message || '未知错误'), 'error');
            }
        })
        .catch(error => {
            console.error('Error:', error);
            hideLoading('saveUserBtn', '保存');
            showMessage('创建失败，请重试', 'error');
        });
}

// 切换用户状态
function toggleUserStatus(userId, currentStatus) {
    const newStatus = currentStatus === 'active' ? 'disabled' : 'active';
    const actionText = newStatus === 'active' ? '启用' : '禁用';

    if (confirm(`确定要${actionText}此用户吗？`)) {
        fetch(`/admin/users/${userId}/status`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({status: newStatus})
        })
            .then(response => response.json())
            .then(data => {
                if (data.success) {
                    showMessage(`用户${actionText}成功`, 'success');
                    // 重新加载用户数据
                    fetchUsers(currentPage);
                } else {
                    showMessage(`${actionText}失败: ` + data.message, 'error');
                }
            })
            .catch(error => {
                console.error('Error:', error);
                showMessage(`${actionText}失败，请重试`, 'error');
            });
    }
}

// 删除用户
function deleteUser(userId, username) {
    if (confirm(`确定要删除用户 "${username}" 吗？此操作不可恢复！`)) {
        fetch(`/admin/users/${userId}`, {
            method: 'DELETE'
        })
            .then(response => response.json())
            .then(data => {
                if (data.success) {
                    showMessage('用户删除成功', 'success');
                    // 重新加载用户数据
                    fetchUsers(currentPage);
                } else {
                    showMessage('删除失败: ' + data.message, 'error');
                }
            })
            .catch(error => {
                console.error('Error:', error);
                showMessage('删除失败，请重试', 'error');
            });
    }
}

// 格式化日期时间
function formatDateTime(dateTime) {
    if (!dateTime) return '';
    try {
        const date = new Date(dateTime);
        if (isNaN(date.getTime())) return '';

        return date.toLocaleString('zh-CN', {
            year: 'numeric',
            month: '2-digit',
            day: '2-digit',
            hour: '2-digit',
            minute: '2-digit'
        }).replace(/\//g, '-');
    } catch (e) {
        return '';
    }
}

// 显示消息提示
function showMessage(message, type) {
    const alertClass = type === 'success' ? 'alert-success' :
        type === 'error' ? 'alert-danger' :
            type === 'warning' ? 'alert-warning' : 'alert-info';
    const icon = type === 'success' ? 'fa-check-circle' :
        type === 'error' ? 'fa-exclamation-circle' :
            type === 'warning' ? 'fa-exclamation-triangle' : 'fa-info-circle';

    const alertHtml = `
        <div class="alert ${alertClass} alert-dismissible fade show alert-message" role="alert">
            <i class="fas ${icon} me-2"></i>
            ${message}
            <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
        </div>
    `;

    // 移除现有的消息
    $('.alert-message').remove();

    // 添加新消息
    $('#alertContainer').html(alertHtml);

    // 3秒后自动消失
    setTimeout(() => {
        $('.alert-message').alert('close');
    }, 3000);
}

// 显示加载状态
function showLoading(elementId, text) {
    if (elementId === 'main-content') {
        $('#' + elementId).append(`
            <div class="loading-overlay">
                <div class="spinner-border text-primary" role="status">
                    <span class="visually-hidden">加载中...</span>
                </div>
                <div class="loading-text">${text}</div>
            </div>
        `);
    } else if (elementId === 'viewUserModal') {
        const modalBody = $('#viewUserModal .modal-body');
        modalBody.prepend(`
            <div class="loading-overlay">
                <div class="spinner-border text-primary" role="status">
                    <span class="visually-hidden">加载中...</span>
                </div>
                <div class="loading-text">${text}</div>
            </div>
        `);
    } else {
        const button = $('#' + elementId);
        button.prop('disabled', true);
        button.html(`<span class="spinner-border spinner-border-sm me-2" role="status"></span>${text}`);
    }
}

// 隐藏加载状态
function hideLoading(elementId, buttonText) {
    if (elementId === 'main-content' || elementId === 'viewUserModal') {
        $('.loading-overlay').remove();
    } else {
        const button = $('#' + elementId);
        button.prop('disabled', false);
        if (buttonText) {
            button.html(buttonText);
        }
    }
}

// 表单验证
function validateForm(formData) {
    if (!formData.username || formData.username.trim().length < 3) {
        showMessage('用户名至少需要3个字符', 'error');
        return false;
    }
    if (!formData.password || formData.password.length < 6) {
        showMessage('密码至少需要6个字符', 'error');
        return false;
    }
    if (!formData.role) {
        showMessage('请选择用户角色', 'error');
        return false;
    }
    if (!formData.phone || !isValidPhone(formData.phone)) {
        showMessage('请输入有效的11位手机号码', 'error');
        return false;
    }
    if (formData.email && !isValidEmail(formData.email)) {
        showMessage('请输入有效的邮箱地址', 'error');
        return false;
    }
    return true;
}

// 更新用户表单验证
function validateUpdateForm(formData) {
    if (!formData.username || formData.username.trim().length < 3) {
        showMessage('用户名至少需要3个字符', 'error');
        return false;
    }
    if (!formData.phone || !isValidPhone(formData.phone)) {
        showMessage('请输入有效的11位手机号码', 'error');
        return false;
    }
    if (formData.email && !isValidEmail(formData.email)) {
        showMessage('请输入有效的邮箱地址', 'error');
        return false;
    }
    return true;
}

// 手机号验证
function isValidPhone(phone) {
    const phoneRegex = /^1[3-9]\d{9}$/;
    return phoneRegex.test(phone);
}

// 邮箱验证
function isValidEmail(email) {
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    return emailRegex.test(email);
}

// 分页函数
function updatePagination() {
    const paginationContainer = $('#paginationContainer');
    paginationContainer.empty();

    if (totalPages <= 1) return;

    // 添加上一页按钮
    const prevButton = `<li class="page-item ${currentPage === 1 ? 'disabled' : ''}">
        <a class="page-link" href="#" data-page="${currentPage - 1}">上一页</a>
    </li>`;
    paginationContainer.append(prevButton);

    // 添加页码按钮
    const maxVisiblePages = 5;
    let startPage = Math.max(1, currentPage - Math.floor(maxVisiblePages / 2));
    let endPage = Math.min(totalPages, startPage + maxVisiblePages - 1);

    if (endPage - startPage + 1 < maxVisiblePages) {
        startPage = Math.max(1, endPage - maxVisiblePages + 1);
    }

    for (let i = startPage; i <= endPage; i++) {
        const pageButton = `<li class="page-item ${i === currentPage ? 'active' : ''}">
            <a class="page-link" href="#" data-page="${i}">${i}</a>
        </li>`;
        paginationContainer.append(pageButton);
    }

    // 添加下一页按钮
    const nextButton = `<li class="page-item ${currentPage === totalPages ? 'disabled' : ''}">
        <a class="page-link" href="#" data-page="${currentPage + 1}">下一页</a>
    </li>`;
    paginationContainer.append(nextButton);
}