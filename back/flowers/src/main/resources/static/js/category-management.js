/**
 * 鲜花分类管理系统 - 表格行样式
 */

class CategoryManagementSystem {
    constructor() {
        this.categories = [];
        this.filteredCategories = [];
        this.currentPage = 1;
        this.pageSize = 8; // 每页显示8条
        this.totalRecords = 0;
        this.filters = {
            search: '',
            status: ''
        };

        console.log('CategoryManagementSystem initialized');
    }

    async init() {
        console.log('Initializing CategoryManagementSystem');

        try {
            // 绑定事件
            this.bindEvents();
            console.log('Events bound');

            // 加载分类数据
            await this.loadCategories();
            console.log('Categories loaded');

        } catch (error) {
            console.error('Error during CategoryManagementSystem initialization:', error);
            this.showMessage('系统初始化失败，请刷新页面重试', 'error');
        }

        console.log('CategoryManagementSystem initialization complete');
    }

    bindEvents() {
        console.log('Binding category management events');

        // 添加分类按钮
        document.getElementById('addCategoryBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.showAddCategoryModal();
        });

        // 刷新按钮
        document.getElementById('refreshCategoriesBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.loadCategories();
        });

        // 搜索按钮
        document.getElementById('searchCategoriesBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.applyFilters();
        });

        // 搜索输入框回车事件
        document.getElementById('searchCategories')?.addEventListener('keypress', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                this.applyFilters();
            }
        });

        // 状态筛选
        document.getElementById('statusFilter')?.addEventListener('change', () => {
            this.applyFilters();
        });

        // 筛选确定按钮
        document.getElementById('applyFiltersBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.applyFilters();
        });

        // 重置筛选按钮
        document.getElementById('resetFiltersBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.resetFilters();
        });

        // 保存分类按钮
        document.getElementById('saveCategoryBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.saveCategory();
        });

        // 模态框隐藏时重置表单
        const categoryModal = document.getElementById('categoryModal');
        if (categoryModal) {
            categoryModal.addEventListener('hidden.bs.modal', () => {
                this.resetCategoryForm();
            });
        }

        // 确认删除按钮
        document.getElementById('confirmDeleteBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.executeDeleteCategory();
        });
    }

    async loadCategories() {
        try {
            console.log('Loading categories...');

            // 显示加载状态
            const categoriesTableBody = document.getElementById('categoriesTableBody');
            if (categoriesTableBody) {
                categoriesTableBody.innerHTML = `
                    <tr>
                        <td colspan="7" class="text-center py-5">
                            <div class="spinner-border text-primary" role="status">
                                <span class="visually-hidden">加载中...</span>
                            </div>
                            <p class="mt-3 text-muted">正在加载分类数据...</p>
                        </td>
                    </tr>
                `;
            }

            const response = await fetch('/admin/categories/list', {
                method: 'GET',
                credentials: 'include',
                headers: {
                    'Accept': 'application/json',
                    'Cache-Control': 'no-cache'
                }
            });

            console.log('Categories API response status:', response.status);

            if (response.ok) {
                const data = await response.json();
                console.log('Categories API response data:', data);

                if (data.success && Array.isArray(data.categories)) {
                    // 按sortOrder从小到大排序（1在最前面）
                    this.categories = data.categories.sort((a, b) => {
                        const orderA = a.sortOrder || 0;
                        const orderB = b.sortOrder || 0;
                        return orderA - orderB;
                    });

                    console.log('Successfully loaded categories, count:', this.categories.length);

                    // 应用当前筛选条件
                    this.applyFilters();

                    // 更新统计信息
                    this.updateStatistics();

                } else {
                    console.warn('Categories data format incorrect:', data.message);
                    this.showEmptyTable('加载分类数据失败，请刷新重试');
                }
            } else {
                console.warn('Categories API response error, status:', response.status);
                this.showEmptyTable('无法连接到服务器，请检查网络连接');
            }
        } catch (error) {
            console.error('Error loading categories:', error);
            this.showEmptyTable('加载分类数据时发生错误，请重试');
        }
    }

    applyFilters() {
        console.log('Applying filters');

        this.filters = {
            search: document.getElementById('searchCategories')?.value || '',
            status: document.getElementById('statusFilter')?.value || ''
        };

        this.currentPage = 1;
        this.filterCategories();
    }

    filterCategories() {
        console.log('Filtering categories with:', this.filters);

        let filtered = [...this.categories];

        // 搜索筛选
        if (this.filters.search) {
            const searchTerm = this.filters.search.toLowerCase();
            filtered = filtered.filter(category =>
                category.name.toLowerCase().includes(searchTerm)
            );
        }

        // 状态筛选
        if (this.filters.status) {
            const targetStatus = this.filters.status === 'true';
            filtered = filtered.filter(category =>
                category.isActive === targetStatus
            );
        }

        // 保持按sortOrder排序
        filtered = filtered.sort((a, b) => {
            const orderA = a.sortOrder || 0;
            const orderB = b.sortOrder || 0;
            return orderA - orderB;
        });

        this.filteredCategories = filtered;
        this.totalRecords = filtered.length;

        console.log('Filtered categories count:', filtered.length);

        this.renderCategoriesTable();
        this.updatePagination();
    }

    resetFilters() {
        console.log('Resetting filters');

        document.getElementById('searchCategories').value = '';
        document.getElementById('statusFilter').value = '';

        this.applyFilters();
    }

    renderCategoriesTable() {
        const categoriesTableBody = document.getElementById('categoriesTableBody');
        if (!categoriesTableBody) {
            console.error('Categories table body not found');
            return;
        }

        if (this.filteredCategories.length === 0) {
            this.showEmptyTable('暂无分类数据，点击"添加分类"按钮创建新的分类');
            return;
        }

        // 计算当前页的数据
        const startIndex = (this.currentPage - 1) * this.pageSize;
        const endIndex = Math.min(startIndex + this.pageSize, this.filteredCategories.length);
        const pageData = this.filteredCategories.slice(startIndex, endIndex);

        // 更新分页显示
        const startRecord = startIndex + 1;
        const endRecord = endIndex;
        document.getElementById('startRecord').textContent = startRecord;
        document.getElementById('endRecord').textContent = endRecord;
        document.getElementById('totalRecords').textContent = this.totalRecords;

        let html = '';

        pageData.forEach((category, index) => {
            const isActive = category.isActive !== false;
            const isFeatured = category.isFeatured === true;
            const flowerCount = category.flowerCount || 0;
            const description = category.description || '暂无描述';
            const truncatedDescription = description.length > 30 ? description.substring(0, 30) + '...' : description;

            html += `
                <tr class="category-row ${isFeatured ? 'featured-category' : ''}" data-category-id="${category.id}">
                    <td class="text-center">
                        <span class="category-id">${category.id}</span>
                    </td>
                    <td class="category-name-cell">
                        <strong>${this.escapeHtml(category.name)}</strong>
                    </td>
                    <td class="description-cell" title="${this.escapeHtml(description)}">
                        <small class="text-muted description-text">${this.escapeHtml(truncatedDescription)}</small>
                    </td>
                    <td class="text-center">
                        <span class="badge ${isActive ? 'bg-success' : 'bg-secondary'}">
                            ${isActive ? '启用' : '禁用'}
                        </span>
                    </td>
                    <td class="text-center">
                        <span class="badge bg-info">
                            <i class="fas fa-seedling me-1"></i>${flowerCount}
                        </span>
                    </td>
                    <td class="text-center">
                        <span class="${isFeatured ? 'text-success fw-bold' : 'text-muted'}">
                            ${isFeatured ? '是' : '否'}
                        </span>
                    </td>
                    <td class="text-center">
                        <div class="btn-group btn-group-sm" role="group">
                            <button class="btn btn-outline-primary edit-category-btn" 
                                    data-category-id="${category.id}"
                                    title="编辑分类">
                                <i class="fas fa-edit"></i>
                            </button>
                            <button class="btn btn-outline-${isActive ? 'warning' : 'success'} toggle-status-btn"
                                    data-category-id="${category.id}"
                                    data-is-active="${isActive}"
                                    data-category-name="${this.escapeHtml(category.name)}"
                                    title="${isActive ? '禁用分类' : '启用分类'}">
                                <i class="fas fa-${isActive ? 'toggle-off' : 'toggle-on'}"></i>
                            </button>
                            <button class="btn btn-outline-danger delete-category-btn"
                                    data-category-id="${category.id}"
                                    data-category-name="${this.escapeHtml(category.name)}"
                                    data-flower-count="${flowerCount}"
                                    title="删除分类">
                                <i class="fas fa-trash"></i>
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        });

        categoriesTableBody.innerHTML = html;

        // 绑定分类项的事件
        this.bindCategoryRowEvents();

        console.log('Categories table rendered, count:', pageData.length);
    }

    bindCategoryRowEvents() {
        const categoriesTableBody = document.getElementById('categoriesTableBody');
        if (!categoriesTableBody) return;

        // 编辑按钮
        categoriesTableBody.querySelectorAll('.edit-category-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                const categoryId = btn.dataset.categoryId;
                this.editCategory(categoryId);
            });
        });

        // 启用/禁用按钮
        categoriesTableBody.querySelectorAll('.toggle-status-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                const categoryId = btn.dataset.categoryId;
                const isActive = btn.dataset.isActive === 'true';
                const categoryName = btn.dataset.categoryName;
                this.toggleCategoryStatus(categoryId, isActive, categoryName);
            });
        });

        // 删除按钮
        categoriesTableBody.querySelectorAll('.delete-category-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                const categoryId = btn.dataset.categoryId;
                const categoryName = btn.dataset.categoryName;
                const flowerCount = parseInt(btn.dataset.flowerCount);
                this.showDeleteConfirm(categoryId, categoryName, flowerCount);
            });
        });
    }

    showAddCategoryModal() {
        console.log('Showing add category modal');

        document.getElementById('modalTitle').textContent = '添加分类';
        document.getElementById('categoryId').value = '';
        document.getElementById('categoryForm').reset();
        document.getElementById('categorySortOrder').value = '0';
        document.getElementById('categoryStatus').value = 'true';
        document.getElementById('isFeatured').checked = false;

        const modal = new bootstrap.Modal(document.getElementById('categoryModal'));
        modal.show();
    }

    editCategory(categoryId) {
        console.log('Editing category ID:', categoryId);

        const category = this.categories.find(c => c.id == categoryId);
        if (!category) {
            this.showMessage('找不到指定的分类', 'error');
            return;
        }

        document.getElementById('modalTitle').textContent = '编辑分类';
        document.getElementById('categoryId').value = category.id;
        document.getElementById('categoryName').value = category.name;
        document.getElementById('categoryDescription').value = category.description || '';
        document.getElementById('categorySortOrder').value = category.sortOrder || 0;
        document.getElementById('categoryStatus').value = category.isActive ? 'true' : 'false';
        document.getElementById('isFeatured').checked = category.isFeatured === true;

        const modal = new bootstrap.Modal(document.getElementById('categoryModal'));
        modal.show();
    }

    async saveCategory() {
        const categoryId = document.getElementById('categoryId').value;
        const name = document.getElementById('categoryName').value.trim();
        const description = document.getElementById('categoryDescription').value.trim();
        const sortOrder = parseInt(document.getElementById('categorySortOrder').value) || 0;
        const isActive = document.getElementById('categoryStatus').value === 'true';
        const isFeatured = document.getElementById('isFeatured').checked;

        // 验证表单
        if (!name) {
            this.showMessage('请输入分类名称', 'error');
            return;
        }

        if (name.length < 2 || name.length > 20) {
            this.showMessage('分类名称应为2-20个字符', 'error');
            return;
        }

        const isEditMode = !!categoryId;
        const requestData = {
            name: name,
            description: description,
            sortOrder: sortOrder,
            isActive: isActive,
            isFeatured: isFeatured
        };

        console.log(`Saving category, mode: ${isEditMode ? 'edit' : 'add'}`, requestData);

        // 显示加载状态
        const saveBtn = document.getElementById('saveCategoryBtn');
        const originalHtml = saveBtn.innerHTML;
        saveBtn.disabled = true;
        saveBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>保存中...';

        try {
            let url, method;

            if (isEditMode) {
                url = `/admin/categories/${categoryId}`;
                method = 'PUT';
            } else {
                url = '/admin/categories';
                method = 'POST';
            }

            const response = await fetch(url, {
                method: method,
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify(requestData)
            });

            const data = await response.json();
            console.log('Save response:', data);

            if (data.success) {
                this.showMessage(`分类${isEditMode ? '更新' : '添加'}成功`, 'success');

                // 关闭模态框
                const modal = bootstrap.Modal.getInstance(document.getElementById('categoryModal'));
                if (modal) modal.hide();

                // 重新加载分类
                await this.loadCategories();

            } else {
                this.showMessage(`${isEditMode ? '更新' : '添加'}失败: ${data.message}`, 'error');
            }
        } catch (error) {
            console.error('Error saving category:', error);
            this.showMessage(`${isEditMode ? '更新' : '添加'}失败，请重试`, 'error');
        } finally {
            // 恢复按钮状态
            saveBtn.disabled = false;
            saveBtn.innerHTML = originalHtml;
        }
    }

    async toggleCategoryStatus(categoryId, currentStatus, categoryName) {
        const newStatus = !currentStatus;
        const actionText = newStatus ? '启用' : '禁用';
        const confirmText = `确定要${actionText}分类 "${categoryName}" 吗？`;

        if (!confirm(confirmText)) {
            return;
        }

        try {
            console.log(`Toggling category status, ID: ${categoryId}, current: ${currentStatus}, new: ${newStatus}`);

            const response = await fetch(`/admin/categories/${categoryId}`, {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({
                    isActive: newStatus
                })
            });

            const data = await response.json();
            console.log('Toggle status response:', data);

            if (data.success) {
                this.showMessage(`分类"${categoryName}"已${actionText}`, 'success');

                // 重新加载分类数据
                await this.loadCategories();

            } else {
                this.showMessage(`${actionText}失败: ${data.message}`, 'error');
            }
        } catch (error) {
            console.error('Error toggling category status:', error);
            this.showMessage(`${actionText}失败，请重试`, 'error');
        }
    }

    resetCategoryForm() {
        document.getElementById('categoryForm').reset();
        document.getElementById('categoryId').value = '';
        document.getElementById('categorySortOrder').value = '0';
        document.getElementById('categoryStatus').value = 'true';
        document.getElementById('isFeatured').checked = false;
    }

    showDeleteConfirm(categoryId, categoryName, flowerCount) {
        console.log('Showing delete confirmation for category:', categoryName);

        document.getElementById('deleteCategoryName').textContent = categoryName;
        document.getElementById('deleteFlowerCount').textContent = flowerCount;
        document.getElementById('confirmDeleteBtn').dataset.categoryId = categoryId;

        const modal = new bootstrap.Modal(document.getElementById('confirmDeleteModal'));
        modal.show();
    }

    async executeDeleteCategory() {
        const categoryId = document.getElementById('confirmDeleteBtn').dataset.categoryId;
        const categoryName = document.getElementById('deleteCategoryName').textContent;

        try {
            console.log('Deleting category ID:', categoryId);

            const response = await fetch(`/admin/categories/${categoryId}`, {
                method: 'DELETE'
            });

            const data = await response.json();
            console.log('Delete response:', data);

            if (data.success) {
                this.showMessage(`分类"${categoryName}"删除成功`, 'success');

                // 关闭确认模态框
                const modal = bootstrap.Modal.getInstance(document.getElementById('confirmDeleteModal'));
                if (modal) modal.hide();

                // 重新加载分类
                await this.loadCategories();

            } else {
                this.showMessage(`删除失败: ${data.message}`, 'error');
            }
        } catch (error) {
            console.error('Error deleting category:', error);
            this.showMessage('删除失败，请重试', 'error');
        }
    }

    updateStatistics() {
        const total = this.categories.length;
        const active = this.categories.filter(c => c.isActive).length;
        const inactive = total - active;
        const totalFlowers = this.categories.reduce((sum, c) => sum + (c.flowerCount || 0), 0);

        document.getElementById('totalCategories').textContent = total;
        document.getElementById('activeCategories').textContent = active;
        document.getElementById('inactiveCategories').textContent = inactive;
        document.getElementById('totalFlowersInCategories').textContent = totalFlowers;
    }

    updatePagination() {
        const pagination = document.getElementById('paginationContainer');
        if (!pagination) {
            console.error('Pagination container not found');
            return;
        }

        const totalPages = Math.ceil(this.totalRecords / this.pageSize);
        console.log('Updating pagination, totalCount:', this.totalRecords, 'pageSize:', this.pageSize, 'totalPages:', totalPages);

        if (totalPages <= 0) {
            pagination.innerHTML = '';
            return;
        }

        // 清空分页
        pagination.innerHTML = '';

        // 添加首页按钮
        if (this.currentPage > 1) {
            const firstLi = document.createElement('li');
            firstLi.className = 'page-item';
            const firstLink = document.createElement('a');
            firstLink.className = 'page-link';
            firstLink.href = '#';
            firstLink.dataset.page = 1;
            firstLink.innerHTML = '<i class="fas fa-angle-double-left"></i>';
            firstLink.title = '首页';
            firstLi.appendChild(firstLink);
            pagination.appendChild(firstLi);
        } else {
            const firstLi = document.createElement('li');
            firstLi.className = 'page-item disabled';
            const firstSpan = document.createElement('span');
            firstSpan.className = 'page-link';
            firstSpan.innerHTML = '<i class="fas fa-angle-double-left"></i>';
            firstLi.appendChild(firstSpan);
            pagination.appendChild(firstLi);
        }

        // 添加上一页按钮
        if (this.currentPage > 1) {
            const prevLi = document.createElement('li');
            prevLi.className = 'page-item';
            const prevLink = document.createElement('a');
            prevLink.className = 'page-link';
            prevLink.href = '#';
            prevLink.dataset.page = this.currentPage - 1;
            prevLink.innerHTML = '<i class="fas fa-angle-left"></i>';
            prevLink.title = '上一页';
            prevLi.appendChild(prevLink);
            pagination.appendChild(prevLi);
        } else {
            const prevLi = document.createElement('li');
            prevLi.className = 'page-item disabled';
            const prevSpan = document.createElement('span');
            prevSpan.className = 'page-link';
            prevSpan.innerHTML = '<i class="fas fa-angle-left"></i>';
            prevLi.appendChild(prevSpan);
            pagination.appendChild(prevLi);
        }

        // 添加页码按钮
        const maxVisiblePages = 5; // 最多显示5个页码
        let startPage = Math.max(1, this.currentPage - Math.floor(maxVisiblePages / 2));
        let endPage = Math.min(totalPages, startPage + maxVisiblePages - 1);

        if (endPage - startPage + 1 < maxVisiblePages) {
            startPage = Math.max(1, endPage - maxVisiblePages + 1);
        }

        // 添加省略号（如果开始页不是第1页）
        if (startPage > 1) {
            const ellipsisLi = document.createElement('li');
            ellipsisLi.className = 'page-item disabled';
            const ellipsisSpan = document.createElement('span');
            ellipsisSpan.className = 'page-link';
            ellipsisSpan.innerHTML = '...';
            ellipsisLi.appendChild(ellipsisSpan);
            pagination.appendChild(ellipsisLi);
        }

        for (let i = startPage; i <= endPage; i++) {
            const li = document.createElement('li');
            li.className = `page-item ${i === this.currentPage ? 'active' : ''}`;
            const link = document.createElement('a');
            link.className = 'page-link';
            link.href = '#';
            link.dataset.page = i;
            link.textContent = i;
            li.appendChild(link);
            pagination.appendChild(li);
        }

        // 添加省略号（如果结束页不是最后一页）
        if (endPage < totalPages) {
            const ellipsisLi = document.createElement('li');
            ellipsisLi.className = 'page-item disabled';
            const ellipsisSpan = document.createElement('span');
            ellipsisSpan.className = 'page-link';
            ellipsisSpan.innerHTML = '...';
            ellipsisLi.appendChild(ellipsisSpan);
            pagination.appendChild(ellipsisLi);
        }

        // 添加下一页按钮
        if (this.currentPage < totalPages) {
            const nextLi = document.createElement('li');
            nextLi.className = 'page-item';
            const nextLink = document.createElement('a');
            nextLink.className = 'page-link';
            nextLink.href = '#';
            nextLink.dataset.page = this.currentPage + 1;
            nextLink.innerHTML = '<i class="fas fa-angle-right"></i>';
            nextLink.title = '下一页';
            nextLi.appendChild(nextLink);
            pagination.appendChild(nextLi);
        } else {
            const nextLi = document.createElement('li');
            nextLi.className = 'page-item disabled';
            const nextSpan = document.createElement('span');
            nextSpan.className = 'page-link';
            nextSpan.innerHTML = '<i class="fas fa-angle-right"></i>';
            nextLi.appendChild(nextSpan);
            pagination.appendChild(nextSpan);
        }

        // 添加尾页按钮
        if (this.currentPage < totalPages) {
            const lastLi = document.createElement('li');
            lastLi.className = 'page-item';
            const lastLink = document.createElement('a');
            lastLink.className = 'page-link';
            lastLink.href = '#';
            lastLink.dataset.page = totalPages;
            lastLink.innerHTML = '<i class="fas fa-angle-double-right"></i>';
            lastLink.title = '尾页';
            lastLi.appendChild(lastLink);
            pagination.appendChild(lastLi);
        } else {
            const lastLi = document.createElement('li');
            lastLi.className = 'page-item disabled';
            const lastSpan = document.createElement('span');
            lastSpan.className = 'page-link';
            lastSpan.innerHTML = '<i class="fas fa-angle-double-right"></i>';
            lastLi.appendChild(lastSpan);
            pagination.appendChild(lastLi);
        }

        console.log('Pagination updated with', totalPages, 'pages');

        // 绑定分页事件
        pagination.querySelectorAll('.page-link').forEach(link => {
            link.addEventListener('click', (e) => {
                e.preventDefault();
                const page = parseInt(e.target.closest('.page-link').dataset.page);
                if (page && page !== this.currentPage && page >= 1 && page <= totalPages) {
                    this.currentPage = page;
                    this.renderCategoriesTable();
                }
            });
        });
    }

    showEmptyTable(message) {
        const categoriesTableBody = document.getElementById('categoriesTableBody');
        if (!categoriesTableBody) return;

        categoriesTableBody.innerHTML = `
            <tr>
                <td colspan="7" class="text-center py-5">
                    <i class="fas fa-tags fa-3x text-muted mb-3"></i>
                    <p class="text-muted">${message}</p>
                    <button class="btn btn-primary" id="addCategoryFromEmptyBtn">
                        <i class="fas fa-plus me-2"></i>添加分类
                    </button>
                </td>
            </tr>
        `;

        // 绑定添加按钮事件
        document.getElementById('addCategoryFromEmptyBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.showAddCategoryModal();
        });

        // 隐藏分页
        document.getElementById('paginationContainer').innerHTML = '';
    }

    showMessage(message, type = 'info') {
        const alertClass = type === 'error' ? 'alert-danger' :
            type === 'success' ? 'alert-success' : 'alert-info';
        const icon = type === 'error' ? 'fa-exclamation-circle' :
            type === 'success' ? 'fa-check-circle' : 'fa-info-circle';

        const alert = document.createElement('div');
        alert.className = `alert ${alertClass} alert-dismissible fade show alert-message`;
        alert.innerHTML = `
        <i class="fas ${icon} me-2"></i>
        ${message}
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    `;

        const container = document.getElementById('alertContainer');
        if (container) {
            // 移除之前的消息
            const existingAlerts = container.querySelectorAll('.alert-message');
            existingAlerts.forEach(alert => alert.remove());

            container.appendChild(alert);

            // 5秒后自动消失
            setTimeout(() => {
                if (alert.parentNode) {
                    alert.remove();
                }
            }, 5000);
        }
    }

    escapeHtml(text) {
        if (!text) return '';
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    }
}

// 初始化
document.addEventListener('DOMContentLoaded', () => {
    console.log('DOM fully loaded, initializing CategoryManagementSystem');

    window.categoryManagementSystem = new CategoryManagementSystem();

    setTimeout(() => {
        window.categoryManagementSystem.init().catch(error => {
            console.error('Failed to initialize CategoryManagementSystem:', error);
            window.categoryManagementSystem.showMessage('系统初始化失败，请刷新页面重试', 'error');
        });
    }, 100);
});