/**
 * 鲜花分类管理系统 - 适应新界面
 */

class CategoryManagementSystem {
    constructor() {
        this.categories = [];
        this.filteredCategories = [];
        this.selectedCategories = new Set(); // 存储选中的分类ID
        this.currentPage = 1;
        this.pageSize = 5; // 与鲜花管理保持一致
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

            // 初始化统计
            this.updateStatistics();
            console.log('Statistics updated');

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

        // 批量操作按钮
        document.getElementById('selectAllCategories')?.addEventListener('change', (e) => {
            this.toggleSelectAll(e.target.checked);
        });

        document.getElementById('batchEnableBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.showBatchConfirm('enable', '启用');
        });

        document.getElementById('batchDisableBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.showBatchConfirm('disable', '禁用');
        });

        document.getElementById('batchDeleteBtn')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.showBatchConfirm('delete', '删除');
        });

        document.getElementById('confirmBatchOperation')?.addEventListener('click', (e) => {
            e.preventDefault();
            this.executeBatchOperation();
        });
    }

    async loadCategories() {
        try {
            console.log('Loading categories...');

            // 显示加载状态
            const categoriesList = document.getElementById('categoriesList');
            if (categoriesList) {
                categoriesList.innerHTML = `
                    <div class="text-center py-5">
                        <div class="spinner-border text-primary" role="status">
                            <span class="visually-hidden">加载中...</span>
                        </div>
                        <p class="mt-3 text-muted">正在加载分类数据...</p>
                    </div>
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
                    this.categories = data.categories;
                    console.log('Successfully loaded categories, count:', this.categories.length);

                    // 应用当前筛选条件
                    this.applyFilters();

                    // 更新统计信息
                    this.updateStatistics();

                } else {
                    console.warn('Categories data format incorrect:', data.message);
                    this.showEmptyState('加载分类数据失败，请刷新重试');
                }
            } else {
                console.warn('Categories API response error, status:', response.status);
                this.showEmptyState('无法连接到服务器，请检查网络连接');
            }
        } catch (error) {
            console.error('Error loading categories:', error);
            this.showEmptyState('加载分类数据时发生错误，请重试');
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

        this.filteredCategories = filtered;
        this.totalRecords = filtered.length;

        console.log('Filtered categories count:', filtered.length);

        this.renderCategories();
        this.updatePagination();
    }

    resetFilters() {
        console.log('Resetting filters');

        document.getElementById('searchCategories').value = '';
        document.getElementById('statusFilter').value = '';

        this.applyFilters();
    }

    renderCategories() {
        const categoriesList = document.getElementById('categoriesList');
        if (!categoriesList) {
            console.error('Categories list container not found');
            return;
        }

        if (this.filteredCategories.length === 0) {
            this.showEmptyState('暂无分类数据，点击"添加分类"按钮创建新的分类');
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

        let html = '<div class="row g-3">';

        pageData.forEach((category) => {
            const isActive = category.isActive !== false;
            const flowerCount = category.flowerCount || 0;
            const isSelected = this.selectedCategories.has(category.id);

            html += `
                <div class="col-md-6 col-lg-4">
                    <div class="card category-item ${isSelected ? 'active' : ''}" 
                         data-category-id="${category.id}">
                        <div class="card-body">
                            <div class="d-flex align-items-center mb-2">
                                <div class="form-check me-2">
                                    <input class="form-check-input category-checkbox" 
                                           type="checkbox" 
                                           value="${category.id}"
                                           ${isSelected ? 'checked' : ''}>
                                </div>
                                <h6 class="card-title mb-0 category-name">${this.escapeHtml(category.name)}</h6>
                                <div class="ms-auto">
                                    <span class="badge ${isActive ? 'bg-success' : 'bg-secondary'} me-1">
                                        ${isActive ? '启用' : '禁用'}
                                    </span>
                                    <span class="badge bg-info">
                                        排序: ${category.sortOrder || 0}
                                    </span>
                                </div>
                            </div>
                            
                            <div class="category-meta mb-3">
                                <span class="badge bg-secondary me-2">ID: ${category.id}</span>
                                <span class="badge bg-primary">
                                    <i class="fas fa-seedling me-1"></i>${flowerCount} 鲜花
                                </span>
                            </div>
                            
                            <div class="category-actions d-flex justify-content-end">
                                <button class="btn btn-sm btn-outline-primary me-1 edit-category-btn" 
                                        data-category-id="${category.id}"
                                        title="编辑分类">
                                    <i class="fas fa-edit"></i>
                                </button>
                                <button class="btn btn-sm btn-outline-danger delete-category-btn"
                                        data-category-id="${category.id}"
                                        data-category-name="${this.escapeHtml(category.name)}"
                                        data-flower-count="${flowerCount}"
                                        title="删除分类">
                                    <i class="fas fa-trash"></i>
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            `;
        });

        html += '</div>';
        categoriesList.innerHTML = html;

        // 绑定分类项的事件
        this.bindCategoryItemEvents();

        // 更新批量操作区域的显示
        this.updateBatchOperationSection();

        console.log('Categories rendered, count:', pageData.length);
    }

    bindCategoryItemEvents() {
        const categoriesList = document.getElementById('categoriesList');
        if (!categoriesList) return;

        // 选择框事件
        categoriesList.querySelectorAll('.category-checkbox').forEach(checkbox => {
            checkbox.addEventListener('change', (e) => {
                const categoryId = parseInt(e.target.value);
                if (e.target.checked) {
                    this.selectedCategories.add(categoryId);
                    e.target.closest('.category-item').classList.add('active');
                } else {
                    this.selectedCategories.delete(categoryId);
                    e.target.closest('.category-item').classList.remove('active');
                }
                this.updateBatchOperationSection();
            });
        });

        // 编辑按钮
        categoriesList.querySelectorAll('.edit-category-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                const categoryId = btn.dataset.categoryId;
                this.editCategory(categoryId);
            });
        });

        // 删除按钮
        categoriesList.querySelectorAll('.delete-category-btn').forEach(btn => {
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

    toggleSelectAll(checked) {
        const checkboxes = document.querySelectorAll('.category-checkbox');
        const startIndex = (this.currentPage - 1) * this.pageSize;
        const endIndex = Math.min(startIndex + this.pageSize, this.filteredCategories.length);
        const pageData = this.filteredCategories.slice(startIndex, endIndex);

        if (checked) {
            pageData.forEach(category => {
                this.selectedCategories.add(category.id);
            });
        } else {
            pageData.forEach(category => {
                this.selectedCategories.delete(category.id);
            });
        }

        // 更新UI
        checkboxes.forEach(checkbox => {
            checkbox.checked = checked;
            const categoryItem = checkbox.closest('.category-item');
            if (categoryItem) {
                if (checked) {
                    categoryItem.classList.add('active');
                } else {
                    categoryItem.classList.remove('active');
                }
            }
        });

        this.updateBatchOperationSection();
    }

    updateBatchOperationSection() {
        const hasSelection = this.selectedCategories.size > 0;
        const batchSection = document.getElementById('batchOperationSection');
        const selectedCountText = document.getElementById('selectedCountText');
        const selectAllCheckbox = document.getElementById('selectAllCategories');

        if (batchSection) {
            batchSection.style.display = hasSelection ? 'block' : 'none';
        }

        if (selectedCountText) {
            selectedCountText.textContent = `已选择 ${this.selectedCategories.size} 项`;
        }

        if (selectAllCheckbox) {
            // 更新全选状态（检查当前页是否全部选中）
            const checkboxes = document.querySelectorAll('.category-checkbox');
            const allChecked = checkboxes.length > 0 && Array.from(checkboxes).every(cb => cb.checked);
            selectAllCheckbox.checked = allChecked;
            selectAllCheckbox.indeterminate = !allChecked && this.selectedCategories.size > 0;
        }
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
        document.getElementById('isFeatured').checked = category.isFeatured || false;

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

                // 从选中集合中移除
                this.selectedCategories.delete(parseInt(categoryId));
                this.updateBatchOperationSection();

            } else {
                this.showMessage(`删除失败: ${data.message}`, 'error');
            }
        } catch (error) {
            console.error('Error deleting category:', error);
            this.showMessage('删除失败，请重试', 'error');
        }
    }

    showBatchConfirm(action, actionText) {
        const categoryIds = Array.from(this.selectedCategories);
        if (categoryIds.length === 0) {
            this.showMessage('请先选择要操作的分类', 'error');
            return;
        }
        let message = '';
        const count = categoryIds.length;

        switch (action) {
            case 'enable':
                message = `确定要启用 ${count} 个选中的分类吗？`;
                break;
            case 'disable':
                message = `确定要禁用 ${count} 个选中的分类吗？`;
                break;
            case 'delete':
                message = `确定要删除 ${count} 个选中的分类吗？此操作不可撤销！`;
                break;
            default:
                this.showMessage('无效的操作类型', 'error');
                return;
        }

        document.getElementById('batchConfirmMessage').innerHTML = `
        <div class="alert alert-warning mb-0">
            <i class="fas fa-exclamation-triangle me-2"></i>
            ${message}
        </div>
    `;

        document.getElementById('batchConfirmModalLabel').innerHTML = `
        <i class="fas fa-exclamation-triangle me-2 text-warning"></i>批量${actionText}确认
    `;

        document.getElementById('confirmBatchOperation').dataset.action = action;
        document.getElementById('confirmBatchOperation').dataset.categoryIds = JSON.stringify(categoryIds);

        const modal = new bootstrap.Modal(document.getElementById('batchConfirmModal'));
        modal.show();
    }

    async executeBatchOperation() {
        const action = document.getElementById('confirmBatchOperation').dataset.action;
        const categoryIds = JSON.parse(document.getElementById('confirmBatchOperation').dataset.categoryIds);

        if (!action || categoryIds.length === 0) {
            this.showMessage('请选择要执行的操作和分类', 'error');
            return;
        }

        try {
            let url, method, body;

            switch (action) {
                case 'enable':
                case 'disable':
                    url = '/admin/categories/batch-status';
                    method = 'POST';
                    body = JSON.stringify({
                        categoryIds: categoryIds,
                        isActive: action === 'enable'
                    });
                    break;

                case 'delete':
                    url = '/admin/categories/batch-delete';
                    method = 'POST';
                    body = JSON.stringify({
                        categoryIds: categoryIds
                    });
                    break;

                default:
                    this.showMessage('无效的操作类型', 'error');
                    return;
            }

            const response = await fetch(url, {
                method: method,
                headers: {
                    'Content-Type': 'application/json'
                },
                body: body
            });

            const data = await response.json();

            if (data.success) {
                const actionText = {
                    'enable': '启用',
                    'disable': '禁用',
                    'delete': '删除'
                }[action];

                this.showMessage(`批量${actionText}操作成功`, 'success');

                // 关闭模态框
                const modal = bootstrap.Modal.getInstance(document.getElementById('batchConfirmModal'));
                if (modal) modal.hide();

                // 清空选择
                this.selectedCategories.clear();
                this.updateBatchOperationSection();

                // 重新加载分类
                await this.loadCategories();

            } else {
                this.showMessage(`批量操作失败: ${data.message}`, 'error');
            }
        } catch (error) {
            console.error('Error executing batch operation:', error);
            this.showMessage('批量操作失败，请重试', 'error');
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
        for (let i = 1; i <= totalPages; i++) {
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
            pagination.appendChild(nextLi);
        }

        console.log('Pagination updated with', totalPages, 'pages');

        // 绑定分页事件
        pagination.querySelectorAll('.page-link').forEach(link => {
            link.addEventListener('click', (e) => {
                e.preventDefault();
                const page = parseInt(e.target.closest('.page-link').dataset.page);
                if (page && page !== this.currentPage && page >= 1 && page <= totalPages) {
                    this.currentPage = page;
                    this.renderCategories();
                }
            });
        });
    }

    showEmptyState(message) {
        const categoriesList = document.getElementById('categoriesList');
        if (!categoriesList) return;

        categoriesList.innerHTML = `
        <div class="empty-state">
            <i class="fas fa-tags fa-3x text-muted mb-3"></i>
            <p class="text-muted">${message}</p>
            <button class="btn btn-primary" id="addCategoryFromEmptyBtn">
                <i class="fas fa-plus me-2"></i>添加分类
            </button>
        </div>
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
    }}

// 初始化
document.addEventListener('DOMContentLoaded', () => {
    console.log('DOM fully loaded, initializing CategoryManagementSystem');

    text
    window.categoryManagementSystem = new CategoryManagementSystem();

    setTimeout(() => {
        window.categoryManagementSystem.init().catch(error => {
            console.error('Failed to initialize CategoryManagementSystem:', error);
            window.categoryManagementSystem.showMessage('系统初始化失败，请刷新页面重试', 'error');
        });
    }, 100);
});