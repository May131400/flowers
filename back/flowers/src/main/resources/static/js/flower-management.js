/**
 * 鲜花管理系统 - 完全重构版本
 * 修复版本：修复表单验证、分页和编辑功能
 */

// 全局变量
let flowerManagement = null;

// 工具函数
const FlowerUtils = {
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
            container.innerHTML = '';
            container.appendChild(alert);
        }

        setTimeout(() => {
            if (alert.parentNode) {
                alert.remove();
            }
        }, 5000);
    },

    escapeHtml(text) {
        if (!text) return '';
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    },

    formatDate(dateString) {
        if (!dateString) return '未知';
        try {
            const date = new Date(dateString);
            return date.toLocaleDateString('zh-CN');
        } catch (e) {
            return dateString;
        }
    },

    getElement(id) {
        return document.getElementById(id);
    },

    getValue(id) {
        const element = this.getElement(id);
        return element ? element.value : '';
    },

    setValue(id, value) {
        const element = this.getElement(id);
        if (element) {
            element.value = value || '';
        }
    }
};

// 图片上传器
class ImageUploader {
    constructor() {
        this.defaultImage = '/images/default-flower.jpg';
        console.log('ImageUploader initialized');
    }

    init() {
        console.log('Initializing image uploader events');
        this.bindEvents();
    }

    bindEvents() {
        console.log('Binding image uploader events');

        // 添加图片上传相关事件
        const addImageUpload = document.getElementById('addImageUpload');
        const addImageFile = document.getElementById('addImageFile');
        const addClearImageBtn = document.getElementById('addClearImageBtn');
        const addChangeImageBtn = document.getElementById('addChangeImageBtn');

        if (addImageUpload && addImageFile) {
            addImageUpload.addEventListener('click', (e) => {
                e.stopPropagation();
                console.log('Add image upload clicked');
                addImageFile.click();
            });
        }

        if (addImageFile) {
            addImageFile.addEventListener('change', (e) => {
                e.stopPropagation();
                console.log('Add image file changed');
                this.handleImageSelect(e, 'add');
            });
        }

        if (addClearImageBtn) {
            addClearImageBtn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                console.log('Clear add image clicked');
                this.clearAddImage();
            });
        }

        if (addChangeImageBtn) {
            addChangeImageBtn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                console.log('Change add image clicked');
                if (addImageFile) addImageFile.click();
            });
        }

        // 编辑图片上传相关事件
        const editImageUpload = document.getElementById('editImageUpload');
        const editImageFile = document.getElementById('editImageFile');
        const editClearImageBtn = document.getElementById('editClearImageBtn');
        const editChangeImageBtn = document.getElementById('editChangeImageBtn');

        if (editImageUpload && editImageFile) {
            editImageUpload.addEventListener('click', (e) => {
                e.stopPropagation();
                console.log('Edit image upload clicked');
                editImageFile.click();
            });
        }

        if (editImageFile) {
            editImageFile.addEventListener('change', (e) => {
                e.stopPropagation();
                console.log('Edit image file changed');
                this.handleImageSelect(e, 'edit');
            });
        }

        if (editClearImageBtn) {
            editClearImageBtn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                console.log('Clear edit image clicked');
                this.clearEditImage();
            });
        }

        if (editChangeImageBtn) {
            editChangeImageBtn.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                console.log('Change edit image clicked');
                if (editImageFile) editImageFile.click();
            });
        }
    }

    handleImageSelect(event, type) {
        console.log(`handleImageSelect called for type: ${type}`);
        const file = event.target.files[0];
        if (!file) {
            console.log('No file selected');
            return;
        }

        console.log('Selected file:', file.name, file.type, file.size);

        if (!this.validateImageFile(file)) {
            FlowerUtils.showMessage('请选择有效的图片文件（JPG、PNG、GIF，最大2MB）', 'error');
            return;
        }

        this.previewImage(file, type);
    }

    validateImageFile(file) {
        const validTypes = ['image/jpeg', 'image/jpg', 'image/png', 'image/gif'];
        const maxSize = 2 * 1024 * 1024; // 2MB

        if (!validTypes.includes(file.type)) {
            console.log('Invalid file type:', file.type);
            return false;
        }

        if (file.size > maxSize) {
            console.log('File too large:', file.size);
            return false;
        }

        return true;
    }

    previewImage(file, type) {
        console.log(`Previewing image for type: ${type}`);
        const reader = new FileReader();

        reader.onload = (e) => {
            const imageUrl = e.target.result;
            console.log('Image loaded successfully');

            if (type === 'add') {
                this.updateImagePreview('add', imageUrl);
            } else {
                this.updateImagePreview('edit', imageUrl);
            }
        };

        reader.onerror = () => {
            console.error('Failed to read image file');
            FlowerUtils.showMessage('图片读取失败，请重试', 'error');
        };

        reader.readAsDataURL(file);
    }

    updateImagePreview(type, imageUrl) {
        const previewId = type === 'add' ? 'addImagePreview' : 'editImagePreview';
        const placeholderId = type === 'add' ? 'addUploadPlaceholder' : 'editUploadPlaceholder';
        const buttonsId = type === 'add' ? 'addUploadButtons' : 'editUploadButtons';
        const uploadId = type === 'add' ? 'addImageUpload' : 'editImageUpload';
        const urlInputId = type === 'add' ? 'addImageUrl' : 'editImageUrl';

        const preview = document.getElementById(previewId);
        const placeholder = document.getElementById(placeholderId);
        const buttons = document.getElementById(buttonsId);
        const upload = document.getElementById(uploadId);
        const urlInput = document.getElementById(urlInputId);

        if (preview) {
            preview.src = imageUrl;
            preview.style.display = 'block';
            console.log(`${type} preview updated`);
        }

        if (placeholder) {
            placeholder.style.display = 'none';
        }

        if (buttons) {
            buttons.style.display = 'block';
        }

        if (upload) {
            upload.classList.add('has-image');
        }

        if (urlInput) {
            urlInput.value = imageUrl;
        }
    }

    setEditImage(imageUrl) {
        console.log('Setting edit image:', imageUrl);
        if (imageUrl && imageUrl !== this.defaultImage) {
            this.updateImagePreview('edit', imageUrl);
        } else {
            this.clearEditImage();
        }
    }

    clearAddImage() {
        console.log('Clearing add image');
        this.clearImage('add');
    }

    clearEditImage() {
        console.log('Clearing edit image');
        this.clearImage('edit');
    }

    clearImage(type) {
        console.log(`Clearing ${type} image - start`);

        const previewId = type === 'add' ? 'addImagePreview' : 'editImagePreview';
        const placeholderId = type === 'add' ? 'addUploadPlaceholder' : 'editUploadPlaceholder';
        const buttonsId = type === 'add' ? 'addUploadButtons' : 'editUploadButtons';
        const fileInputId = type === 'add' ? 'addImageFile' : 'editImageFile';
        const uploadId = type === 'add' ? 'addImageUpload' : 'editImageUpload';
        const urlInputId = type === 'add' ? 'addImageUrl' : 'editImageUrl';

        console.log('Element IDs:', { previewId, placeholderId, buttonsId, fileInputId, uploadId, urlInputId });

        const preview = document.getElementById(previewId);
        const placeholder = document.getElementById(placeholderId);
        const buttons = document.getElementById(buttonsId);
        const fileInput = document.getElementById(fileInputId);
        const upload = document.getElementById(uploadId);
        const urlInput = document.getElementById(urlInputId);

        console.log('Found elements:', {
            preview: preview ? 'found' : 'not found',
            placeholder: placeholder ? 'found' : 'not found',
            buttons: buttons ? 'found' : 'not found',
            fileInput: fileInput ? 'found' : 'not found',
            upload: upload ? 'found' : 'not found',
            urlInput: urlInput ? 'found' : 'not found'
        });

        if (preview) {
            console.log('Hiding preview');
            preview.style.display = 'none';
            preview.src = '';
        }

        if (placeholder) {
            console.log('Showing placeholder');
            placeholder.style.display = 'block';
        }

        if (buttons) {
            console.log('Hiding buttons');
            buttons.style.display = 'none';
        }

        if (fileInput) {
            console.log('Clearing file input');
            fileInput.value = '';
        }

        if (upload) {
            console.log('Removing has-image class');
            upload.classList.remove('has-image');
        }

        if (urlInput) {
            console.log('Clearing URL input');
            urlInput.value = '';
        }

        console.log(`Clearing ${type} image - complete`);
    }
}

// 分类管理
class CategoryManager {
    constructor() {
        this.categories = [];
        console.log('CategoryManager initialized');
    }

    async init() {
        console.log('Initializing CategoryManager');
        try {
            // 先初始化本地分类，确保前端能工作
            this.loadDefaultCategories();
            console.log('Default categories loaded');

            // 然后异步尝试加载服务器分类
            this.loadCategories().catch(error => {
                console.warn('Failed to load categories from server, using defaults:', error);
            });

            this.bindEvents();
            console.log('CategoryManager initialized successfully');
        } catch (error) {
            console.error('CategoryManager initialization failed:', error);
            // 即使出错也要加载默认分类
            this.loadDefaultCategories();
            this.bindEvents();
        }
    }

    async loadCategories() {
        try {
            console.log('尝试加载分类...');

            // 先使用默认分类确保页面能工作
            this.loadDefaultCategories();

            // 然后尝试从服务器加载
            const response = await fetch('/admin/categories/list', {
                method: 'GET',
                credentials: 'include',
                headers: {
                    'Accept': 'application/json',
                    'Cache-Control': 'no-cache'
                }
            });

            if (response.ok) {
                const data = await response.json();
                console.log('分类API响应:', data);

                if (data.success && Array.isArray(data.categories)) {
                    this.categories = data.categories;
                    this.updateCategorySelects();
                    console.log('成功从服务器加载分类');
                } else {
                    console.warn('分类数据格式不正确，使用默认分类');
                }
            } else {
                console.warn('分类API响应异常，使用默认分类');
            }
        } catch (error) {
            console.error('加载分类时发生错误，使用默认分类:', error);
            // 出错时保持默认分类
        }
    }

    loadDefaultCategories() {
        console.log('Loading default categories');
        this.categories = [
            { id: 1, name: '玫瑰' },
            { id: 2, name: '百合' },
            { id: 3, name: '康乃馨' },
            { id: 4, name: '郁金香' },
            { id: 5, name: '向日葵' },
            { id: 6, name: '兰花' },
            { id: 7, name: '菊花' }
        ];
        this.updateCategorySelects();
    }

    updateCategorySelects() {
        console.log('Updating category selects');
        const selectIds = ['categoryFilter', 'flowerCategory', 'editFlowerCategory'];

        selectIds.forEach(selectId => {
            const select = document.getElementById(selectId);
            if (select) {
                // 保留第一个选项
                const firstOption = select.options[0];
                select.innerHTML = '';
                if (firstOption) {
                    select.appendChild(firstOption);
                } else {
                    const defaultOption = document.createElement('option');
                    defaultOption.value = '';
                    defaultOption.textContent = '选择分类';
                    select.appendChild(defaultOption);
                }

                this.categories.forEach(category => {
                    const option = document.createElement('option');
                    option.value = category.id;
                    option.textContent = category.name;
                    select.appendChild(option);
                });
            }
        });
    }

    bindEvents() {
        console.log('Binding category events');

        // 添加分类
        const saveCategoryBtn = document.getElementById('saveCategoryBtn');
        if (saveCategoryBtn) {
            saveCategoryBtn.addEventListener('click', (e) => {
                e.preventDefault();
                this.handleAddCategory();
            });
        }

        // 快速添加分类
        const quickAddBtns = document.querySelectorAll('#quickAddCategoryBtn, #editQuickAddCategoryBtn');
        quickAddBtns.forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                FlowerUtils.setValue('quickCategoryName', '');
                const modal = new bootstrap.Modal(document.getElementById('quickAddCategoryModal'));
                modal.show();
            });
        });

        // 保存快速分类
        const saveQuickCategoryBtn = document.getElementById('saveQuickCategoryBtn');
        if (saveQuickCategoryBtn) {
            saveQuickCategoryBtn.addEventListener('click', (e) => {
                e.preventDefault();
                this.handleQuickAddCategory();
            });
        }
    }

    async handleAddCategory() {
        const name = FlowerUtils.getValue('categoryName');
        const description = FlowerUtils.getValue('categoryDescription');
        const sortOrder = FlowerUtils.getValue('categorySortOrder');

        if (!name.trim()) {
            FlowerUtils.showMessage('请输入分类名称', 'error');
            return;
        }

        try {
            const response = await fetch('/admin/categories', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({
                    name: name.trim(),
                    description: description,
                    sortOrder: parseInt(sortOrder) || 0
                })
            });

            if (response.ok) {
                const data = await response.json();
                if (data.success) {
                    FlowerUtils.showMessage('分类添加成功', 'success');
                    await this.loadCategories();

                    // 清空表单
                    FlowerUtils.setValue('categoryName', '');
                    FlowerUtils.setValue('categoryDescription', '');
                    FlowerUtils.setValue('categorySortOrder', '0');
                } else {
                    FlowerUtils.showMessage('添加失败: ' + data.message, 'error');
                }
            } else {
                FlowerUtils.showMessage('网络错误，请重试', 'error');
            }
        } catch (error) {
            console.error('Error adding category:', error);
            FlowerUtils.showMessage('添加失败，请重试', 'error');
        }
    }

    async handleQuickAddCategory() {
        const name = FlowerUtils.getValue('quickCategoryName');

        if (!name.trim()) {
            FlowerUtils.showMessage('请输入分类名称', 'error');
            return;
        }

        try {
            const response = await fetch('/admin/categories', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({
                    name: name.trim(),
                    description: '',
                    sortOrder: 0
                })
            });

            if (response.ok) {
                const data = await response.json();
                if (data.success) {
                    FlowerUtils.showMessage('分类添加成功', 'success');

                    // 关闭模态框
                    const modal = bootstrap.Modal.getInstance(document.getElementById('quickAddCategoryModal'));
                    modal.hide();

                    // 重新加载分类
                    await this.loadCategories();

                    // 设置新添加的分类为选中状态
                    const newCategory = this.categories.find(c => c.name === name.trim());
                    if (newCategory) {
                        FlowerUtils.setValue('flowerCategory', newCategory.id);
                        FlowerUtils.setValue('editFlowerCategory', newCategory.id);
                    }
                } else {
                    FlowerUtils.showMessage('添加失败: ' + data.message, 'error');
                }
            } else {
                FlowerUtils.showMessage('网络错误，请重试', 'error');
            }
        } catch (error) {
            console.error('Error adding quick category:', error);
            FlowerUtils.showMessage('添加失败，请重试', 'error');
        }
    }
}

// 鲜花管理主类
class FlowerManagement {
    constructor() {
        this.currentPage = 1;
        this.pageSize = 5;
        this.totalRecords = 0;
        this.filters = {
            search: '',
            category: '',
            status: '',
            stock: ''
        };

        this.imageUploader = new ImageUploader();
        this.categoryManager = new CategoryManager();

        console.log('FlowerManagement initialized');
    }

    async init() {
        console.log('Initializing FlowerManagement');

        try {
            // 先初始化图片上传器
            this.imageUploader.init();
            console.log('Image uploader initialized');

            // 绑定事件
            await this.bindEvents();
            console.log('Events bound');

            // 初始化分类管理器
            await this.categoryManager.init();
            console.log('Category manager initialized');

            // 加载统计和鲜花列表
            await this.loadStatistics();
            console.log('Statistics loaded');

            await this.loadFlowers();
            console.log('Flowers loaded');

        } catch (error) {
            console.error('Error during FlowerManagement initialization:', error);
            FlowerUtils.showMessage('系统初始化失败，部分功能可能不可用', 'error');
        }

        console.log('FlowerManagement initialization complete');
    }

    async bindEvents() {
        console.log('Binding events');

        // 筛选相关事件
        this.bindFilterEvents();

        // 表单相关事件
        this.bindFormEvents();

        // 表格相关事件（事件委托）
        this.bindTableEvents();

        // 按钮相关事件
        this.bindButtonEvents();

        // 模态框相关事件
        this.bindModalEvents();
    }

    bindFilterEvents() {
        const applyFiltersBtn = document.getElementById('applyFiltersBtn');
        const resetFiltersBtn = document.getElementById('resetFiltersBtn');
        const searchBtn = document.getElementById('searchBtn');
        const searchFilter = document.getElementById('searchFilter');

        if (applyFiltersBtn) {
            applyFiltersBtn.addEventListener('click', (e) => {
                e.preventDefault();
                this.applyFilters();
            });
        }

        if (resetFiltersBtn) {
            resetFiltersBtn.addEventListener('click', (e) => {
                e.preventDefault();
                this.resetFilters();
            });
        }

        if (searchBtn) {
            searchBtn.addEventListener('click', (e) => {
                e.preventDefault();
                this.applyFilters();
            });
        }

        if (searchFilter) {
            searchFilter.addEventListener('keypress', (e) => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    this.applyFilters();
                }
            });
        }
    }

    bindFormEvents() {
        // 自动更新状态
        const flowerStock = document.getElementById('flowerStock');
        const flowerStatus = document.getElementById('flowerStatus');
        const editFlowerStock = document.getElementById('editFlowerStock');
        const editFlowerStatus = document.getElementById('editFlowerStatus');

        if (flowerStock && flowerStatus) {
            flowerStock.addEventListener('change', () => {
                if (flowerStock.value == 0) {
                    flowerStatus.value = 'SOLD_OUT';
                } else if (flowerStatus.value === 'SOLD_OUT') {
                    flowerStatus.value = 'AVAILABLE';
                }
            });
        }

        if (editFlowerStock && editFlowerStatus) {
            editFlowerStock.addEventListener('change', () => {
                if (editFlowerStock.value == 0) {
                    editFlowerStatus.value = 'SOLD_OUT';
                } else if (editFlowerStatus.value === 'SOLD_OUT') {
                    editFlowerStatus.value = 'AVAILABLE';
                }
            });
        }
    }

    bindTableEvents() {
        // 使用事件委托处理表格中的按钮点击
        const tableBody = document.getElementById('flowersTableBody');
        if (tableBody) {
            tableBody.addEventListener('click', (e) => {
                const target = e.target;
                console.log('Table body clicked, target:', target);

                // 查找按钮元素
                let button = target.closest('.edit-btn') ||
                    target.closest('.view-btn') ||
                    target.closest('.status-btn') ||
                    target.closest('.delete-btn');

                if (!button && (target.tagName === 'I' || target.tagName === 'SPAN')) {
                    button = target.closest('button');
                }

                if (!button) return;

                e.preventDefault();
                e.stopPropagation();

                if (button.classList.contains('edit-btn')) {
                    const flowerId = button.dataset.flowerId;
                    console.log('Edit button clicked for flower ID:', flowerId);
                    this.editFlower(flowerId);
                } else if (button.classList.contains('view-btn')) {
                    const flowerId = button.dataset.flowerId;
                    console.log('View button clicked for flower ID:', flowerId);
                    this.viewFlower(flowerId);
                } else if (button.classList.contains('status-btn')) {
                    const flowerId = button.dataset.flowerId;
                    const flowerName = button.dataset.flowerName;
                    const currentStatus = button.dataset.currentStatus;
                    console.log('Status button clicked for flower:', flowerName);
                    this.toggleFlowerStatus(flowerId, flowerName, currentStatus);
                } else if (button.classList.contains('delete-btn')) {
                    const flowerId = button.dataset.flowerId;
                    const flowerName = button.dataset.flowerName;
                    console.log('Delete button clicked for flower:', flowerName);
                    this.deleteFlower(flowerId, flowerName);
                }
            });
        }

        // 分页事件
        const pagination = document.getElementById('paginationContainer');
        if (pagination) {
            pagination.addEventListener('click', (e) => {
                const link = e.target.closest('.page-link');
                if (!link) return;

                e.preventDefault();
                e.stopPropagation();

                const page = parseInt(link.dataset.page);
                if (page && page !== this.currentPage && page >= 1) {
                    this.currentPage = page;
                    this.loadFlowers();
                }
            });
        }
    }

    bindButtonEvents() {
        // 保存按钮
        const saveFlowerBtn = document.getElementById('saveFlowerBtn');
        const updateFlowerBtn = document.getElementById('updateFlowerBtn');
        const editFromViewBtn = document.getElementById('editFromViewBtn');

        if (saveFlowerBtn) {
            saveFlowerBtn.addEventListener('click', (e) => {
                e.preventDefault();
                console.log('Save flower button clicked');
                this.createFlower();
            });
        }

        if (updateFlowerBtn) {
            updateFlowerBtn.addEventListener('click', (e) => {
                e.preventDefault();
                console.log('Update flower button clicked');
                this.updateFlower();
            });
        }

        if (editFromViewBtn) {
            editFromViewBtn.addEventListener('click', (e) => {
                e.preventDefault();
                const flowerId = document.getElementById('viewFlowerModal').dataset.flowerId;
                console.log('Edit from view clicked for flower ID:', flowerId);
                const viewModal = bootstrap.Modal.getInstance(document.getElementById('viewFlowerModal'));
                if (viewModal) viewModal.hide();
                this.editFlower(flowerId);
            });
        }
    }

    bindModalEvents() {
        // 添加模态框隐藏时重置
        const addModal = document.getElementById('addFlowerModal');
        if (addModal) {
            addModal.addEventListener('hidden.bs.modal', () => {
                console.log('Add modal hidden, resetting form');
                const form = document.getElementById('addFlowerForm');
                if (form) {
                    form.reset();
                    FlowerUtils.setValue('flowerStock', '0');
                    this.imageUploader.clearAddImage();
                }
            });
        }

        // 编辑模态框隐藏时重置
        const editModal = document.getElementById('editFlowerModal');
        if (editModal) {
            editModal.addEventListener('hidden.bs.modal', () => {
                console.log('Edit modal hidden, resetting form');
                const form = document.getElementById('editFlowerForm');
                if (form) form.reset();
                this.imageUploader.clearEditImage();
            });
        }
    }

    async loadStatistics() {
        try {
            console.log('Loading statistics');
            const response = await fetch('/admin/flowers/stats');
            const data = await response.json();

            if (data.success) {
                console.log('Statistics loaded:', data.stats);
                FlowerUtils.getElement('totalFlowers').textContent = data.stats.totalFlowers || 0;
                FlowerUtils.getElement('availableFlowers').textContent = data.stats.availableFlowers || 0;
                FlowerUtils.getElement('lowStockFlowers').textContent = data.stats.lowStockFlowers || 0;
                FlowerUtils.getElement('todaySales').textContent = data.stats.todaySalesQuantity || 0;
            } else {
                console.error('Failed to load statistics:', data.message);
            }
        } catch (error) {
            console.error('Error loading statistics:', error);
        }
    }

    async loadFlowers() {
        try {
            console.log('Loading flowers, page:', this.currentPage);
            const params = new URLSearchParams({
                page: this.currentPage,
                size: this.pageSize,
                search: this.filters.search,
                category: this.filters.category,
                status: this.filters.status,
                stock: this.filters.stock
            });

            const response = await fetch(`/admin/flowers/list?${params}`);
            const data = await response.json();

            if (data.success) {
                console.log('Flowers loaded:', data.flowers.length);
                this.renderFlowers(data.flowers);
                this.updatePagination(data.totalCount);
                this.totalRecords = data.totalCount;
            } else {
                console.error('Failed to load flowers:', data.message);
                FlowerUtils.showMessage('加载鲜花列表失败: ' + data.message, 'error');
            }
        } catch (error) {
            console.error('Error loading flowers:', error);
            FlowerUtils.showMessage('加载鲜花列表失败，请重试', 'error');
        }
    }

    renderFlowers(flowers) {
        const tbody = document.getElementById('flowersTableBody');
        if (!tbody) {
            console.error('Flowers table body not found');
            return;
        }

        tbody.innerHTML = '';

        if (flowers.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="9" class="text-center text-muted py-4">
                        <i class="fas fa-seedling fa-2x mb-2 d-block"></i>
                        暂无鲜花数据
                    </td>
                </tr>
            `;
            return;
        }

        const startIndex = (this.currentPage - 1) * this.pageSize;

        flowers.forEach((flower, index) => {
            const rowIndex = startIndex + index + 1;
            const row = this.createFlowerRow(flower, rowIndex);
            tbody.appendChild(row);
        });
    }

    createFlowerRow(flower, index) {
        const row = document.createElement('tr');

        // 状态按钮配置
        let statusBtnClass, statusBtnIcon, statusBtnText, statusBtnTitle;
        if (flower.status === 'AVAILABLE') {
            statusBtnClass = 'btn-outline-success';
            statusBtnIcon = 'fa-toggle-on';
            statusBtnText = '在售';
            statusBtnTitle = '点击下架';
        } else if (flower.status === 'DISCONTINUED') {
            statusBtnClass = 'btn-outline-secondary';
            statusBtnIcon = 'fa-toggle-off';
            statusBtnText = '下架';
            statusBtnTitle = '点击上架';
        } else {
            statusBtnClass = 'btn-outline-warning';
            statusBtnIcon = 'fa-toggle-off';
            statusBtnText = '售罄';
            statusBtnTitle = '点击上架';
        }

        row.innerHTML = `
            <td class="index-cell">${index}</td>
            <td>
                <img src="${flower.imageUrl || '/images/default-flower.jpg'}"
                     class="flower-image" alt="鲜花图片"
                     onerror="this.onerror=null;this.src='/images/default-flower.jpg'">
            </td>
            <td>
                <div class="flower-info">
                    <div class="flower-name">${FlowerUtils.escapeHtml(flower.name)}</div>
                    <div class="flower-description table-description small text-muted"
                         title="${FlowerUtils.escapeHtml(flower.description || '暂无描述')}">
                        ${FlowerUtils.escapeHtml(flower.description || '暂无描述')}
                    </div>
                </div>
            </td>
            <td>
                <span class="category-badge">${FlowerUtils.escapeHtml(flower.categoryName || '未分类')}</span>
            </td>
            <td>
                <div class="price">¥${parseFloat(flower.price).toFixed(2)}</div>
            </td>
            <td class="stock-cell">${flower.stock}</td>
            <td>${this.getStatusBadge(flower.status)}</td>
            <td class="small">${FlowerUtils.formatDate(flower.createdTime)}</td>
            <td>
                <div class="btn-group btn-group-sm" role="group">
                    <button class="btn btn-outline-primary action-btn edit-btn"
                            data-flower-id="${flower.id}"
                            title="编辑鲜花">
                        <i class="fas fa-edit"></i>
                    </button>
                    <button class="btn ${statusBtnClass} action-btn status-btn"
                            data-flower-id="${flower.id}"
                            data-flower-name="${FlowerUtils.escapeHtml(flower.name)}"
                            data-current-status="${flower.status}"
                            title="${statusBtnTitle}">
                        <i class="fas ${statusBtnIcon} me-1"></i>${statusBtnText}
                    </button>
                    <button class="btn btn-outline-info action-btn view-btn"
                            data-flower-id="${flower.id}"
                            title="查看详情">
                        <i class="fas fa-eye"></i>
                    </button>
                    <button class="btn btn-outline-danger action-btn delete-btn"
                            data-flower-id="${flower.id}"
                            data-flower-name="${FlowerUtils.escapeHtml(flower.name)}"
                            title="删除鲜花">
                        <i class="fas fa-trash"></i>
                    </button>
                </div>
            </td>
        `;

        return row;
    }

    // 修改表单验证方法，确保能正确找到编辑表单元素
    validateFlowerForm(type) {
        console.log(`Validating ${type} flower form`);

        // 修复：统一元素ID的获取方式
        const prefix = type === 'add' ? '' : 'edit';

        const nameElement = document.getElementById(`${prefix}FlowerName`);
        const categoryElement = document.getElementById(`${prefix}FlowerCategory`);
        const priceElement = document.getElementById(`${prefix}FlowerPrice`);
        const stockElement = document.getElementById(`${prefix}FlowerStock`);

        console.log(`Looking for elements with prefix: ${prefix}`);
        console.log('Found elements:', {
            nameElement: nameElement ? 'found' : 'not found',
            categoryElement: categoryElement ? 'found' : 'not found',
            priceElement: priceElement ? 'found' : 'not found',
            stockElement: stockElement ? 'found' : 'not found'
        });

        // 检查元素是否存在
        if (!nameElement || !categoryElement || !priceElement || !stockElement) {
            console.error('Form elements not found for type:', type);
            // 列出所有可能的相关元素进行调试
            const allIds = [
                'flowerName', 'editFlowerName', 'flowerCategory', 'editFlowerCategory',
                'flowerPrice', 'editFlowerPrice', 'flowerStock', 'editFlowerStock'
            ];
            allIds.forEach(id => {
                const el = document.getElementById(id);
                console.log(`${id}: ${el ? 'exists' : 'not found'}`);
            });
            FlowerUtils.showMessage('表单元素未找到，请检查HTML结构', 'error');
            return false;
        }

        // 获取值
        const name = nameElement.value.trim();
        const category = categoryElement.value;
        const price = priceElement.value;
        const stock = stockElement.value;

        console.log('Form values:', { name, category, price, stock });

        // 验证名称
        if (!name) {
            FlowerUtils.showMessage('请输入鲜花名称', 'error');
            nameElement.focus();
            return false;
        }

        if (name.length < 2 || name.length > 50) {
            FlowerUtils.showMessage('鲜花名称长度应为2-50个字符', 'error');
            nameElement.focus();
            return false;
        }

        // 验证分类
        if (!category || category === '' || category === '0') {
            FlowerUtils.showMessage('请选择分类', 'error');
            categoryElement.focus();
            return false;
        }

        // 验证价格
        const priceNum = parseFloat(price);
        if (isNaN(priceNum) || priceNum <= 0 || priceNum > 999999.99) {
            FlowerUtils.showMessage('请输入有效的价格（0.01 - 999999.99）', 'error');
            priceElement.focus();
            return false;
        }

        // 验证库存
        const stockNum = parseInt(stock);
        if (isNaN(stockNum) || stockNum < 0 || stockNum > 99999) {
            FlowerUtils.showMessage('请输入有效的库存数量（0 - 99999）', 'error');
            stockElement.focus();
            return false;
        }

        console.log('Form validation passed for type:', type);
        return true;
    }

    async createFlower() {
        console.log('Creating flower - start');

        // 验证表单
        if (!this.validateFlowerForm('add')) {
            console.log('Add form validation failed');
            return;
        }

        const formData = new FormData();

        // 直接获取元素值
        const nameElement = document.getElementById('flowerName');
        const categoryElement = document.getElementById('flowerCategory');
        const priceElement = document.getElementById('flowerPrice');
        const stockElement = document.getElementById('flowerStock');
        const descriptionElement = document.getElementById('flowerDescription');
        const statusElement = document.getElementById('flowerStatus');

        if (!nameElement || !categoryElement || !priceElement || !stockElement || !statusElement) {
            console.error('Required form elements not found');
            FlowerUtils.showMessage('表单数据异常，请刷新页面重试', 'error');
            return;
        }

        const name = nameElement.value.trim();
        const categoryId = parseInt(categoryElement.value);
        const price = parseFloat(priceElement.value);
        const stock = parseInt(stockElement.value);
        const description = descriptionElement ? descriptionElement.value.trim() : '';
        let status = statusElement.value;

        console.log('Form data to send:', { name, categoryId, price, stock, description, status });

        // 如果库存为0，自动设置为售罄
        if (stock === 0) {
            status = 'SOLD_OUT';
        }

        // 添加文本字段
        formData.append('name', name);
        formData.append('categoryId', categoryId);
        formData.append('price', price);
        formData.append('stock', stock);
        formData.append('status', status);

        if (description) {
            formData.append('description', description);
        }

        // 处理图片
        const imageFile = document.getElementById('addImageFile').files[0];
        const imageUrlInput = document.getElementById('addImageUrl');
        const imageUrl = imageUrlInput ? imageUrlInput.value : '';

        console.log('Image handling:', {
            hasImageFile: !!imageFile,
            imageUrl: imageUrl,
            hasImageUrl: !!imageUrl
        });

        if (imageFile) {
            formData.append('imageFile', imageFile);
        } else if (imageUrl && imageUrl.trim()) {
            formData.append('imageUrl', imageUrl);
        } else {
            formData.append('useDefaultImage', 'true');
        }

        // 显示加载状态
        const btn = document.getElementById('saveFlowerBtn');
        if (!btn) {
            console.error('Save button not found!');
            return;
        }

        const originalHtml = btn.innerHTML;
        btn.disabled = true;
        btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span> 保存中...';

        try {
            console.log('Sending create request...');

            const response = await fetch('/admin/flowers', {
                method: 'POST',
                body: formData
            });

            const data = await response.json();
            console.log('Create response:', data);

            if (data.success) {
                FlowerUtils.showMessage('鲜花创建成功', 'success');

                // 隐藏模态框
                const modalElement = document.getElementById('addFlowerModal');
                if (modalElement) {
                    const modal = bootstrap.Modal.getInstance(modalElement);
                    if (modal) modal.hide();
                }

                // 刷新数据
                setTimeout(() => {
                    this.loadStatistics();
                    this.loadFlowers();
                }, 500);

            } else {
                FlowerUtils.showMessage('创建失败: ' + (data.message || '未知错误'), 'error');
            }
        } catch (error) {
            console.error('Error creating flower:', error);
            FlowerUtils.showMessage('创建失败，请重试: ' + error.message, 'error');
        } finally {
            // 恢复按钮状态
            btn.disabled = false;
            btn.innerHTML = originalHtml;
        }
    }

    async editFlower(flowerId) {
        console.log('Editing flower ID:', flowerId);

        try {
            const response = await fetch(`/admin/flowers/${flowerId}`);
            const data = await response.json();

            if (data.success) {
                console.log('Flower data received:', data.flower);
                this.populateEditForm(data.flower);

                // 显示编辑模态框
                const modal = new bootstrap.Modal(document.getElementById('editFlowerModal'));
                modal.show();
            } else {
                FlowerUtils.showMessage('获取鲜花信息失败: ' + data.message, 'error');
            }
        } catch (error) {
            console.error('Error getting flower:', error);
            FlowerUtils.showMessage('获取鲜花信息失败', 'error');
        }
    }

    populateEditForm(flower) {
        console.log('Populating edit form for flower:', flower.name);

        // 修复：使用正确的元素ID
        FlowerUtils.setValue('editFlowerId', flower.id);
        FlowerUtils.setValue('editFlowerName', flower.name);
        FlowerUtils.setValue('editFlowerCategory', flower.categoryId || '');
        FlowerUtils.setValue('editFlowerPrice', flower.price);
        FlowerUtils.setValue('editFlowerStock', flower.stock);
        FlowerUtils.setValue('editFlowerStatus', flower.status || 'AVAILABLE');
        FlowerUtils.setValue('editFlowerDescription', flower.description || '');

        // 设置图片
        if (flower.imageUrl) {
            this.imageUploader.setEditImage(flower.imageUrl);
        } else {
            this.imageUploader.clearEditImage();
        }
    }

    async updateFlower() {
        console.log('Updating flower');

        // 验证表单
        if (!this.validateFlowerForm('edit')) {
            console.log('Edit form validation failed');
            return;
        }

        const flowerId = FlowerUtils.getValue('editFlowerId');
        const formData = new FormData();

        // 添加文本字段 - 修复：使用正确的值获取方式
        formData.append('id', flowerId);
        formData.append('name', FlowerUtils.getValue('editFlowerName'));
        formData.append('categoryId', FlowerUtils.getValue('editFlowerCategory'));
        formData.append('price', FlowerUtils.getValue('editFlowerPrice'));
        formData.append('stock', FlowerUtils.getValue('editFlowerStock'));
        formData.append('description', FlowerUtils.getValue('editFlowerDescription'));

        let status = FlowerUtils.getValue('editFlowerStatus');
        const stock = FlowerUtils.getValue('editFlowerStock');
        if (parseInt(stock) === 0) {
            status = 'SOLD_OUT';
        }
        formData.append('status', status);

        // 处理图片
        const imageFile = document.getElementById('editImageFile').files[0];
        const imageUrl = FlowerUtils.getValue('editImageUrl');

        if (imageFile) {
            console.log('Adding new image file');
            formData.append('imageFile', imageFile);
        } else if (!imageUrl) {
            console.log('Using default image');
            formData.append('useDefaultImage', 'true');
        } else {
            console.log('Keeping existing image');
            formData.append('imageUrl', imageUrl);
        }

        // 显示加载状态
        const btn = document.getElementById('updateFlowerBtn');
        if (!btn) {
            console.error('Update button not found!');
            return;
        }

        const originalHtml = btn.innerHTML;
        btn.disabled = true;
        btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span> 保存中...';

        try {
            console.log('Sending update request for flower ID:', flowerId);
            const response = await fetch(`/admin/flowers/${flowerId}`, {
                method: 'PUT',
                body: formData
            });

            const data = await response.json();
            console.log('Update response:', data);

            if (data.success) {
                FlowerUtils.showMessage('鲜花更新成功', 'success');

                // 隐藏模态框
                const modal = bootstrap.Modal.getInstance(document.getElementById('editFlowerModal'));
                if (modal) modal.hide();

                // 刷新数据
                setTimeout(() => {
                    this.loadStatistics();
                    this.loadFlowers();
                }, 500);

            } else {
                FlowerUtils.showMessage('更新失败: ' + data.message, 'error');
            }
        } catch (error) {
            console.error('Error updating flower:', error);
            FlowerUtils.showMessage('更新失败，请重试', 'error');
        } finally {
            // 恢复按钮状态
            btn.disabled = false;
            btn.innerHTML = originalHtml;
        }
    }

    async viewFlower(flowerId) {
        console.log('Viewing flower ID:', flowerId);

        try {
            const response = await fetch(`/admin/flowers/${flowerId}`);
            const data = await response.json();

            if (data.success) {
                this.populateViewModal(data.flower);
                document.getElementById('viewFlowerModal').dataset.flowerId = flowerId;

                // 显示查看模态框
                const modal = new bootstrap.Modal(document.getElementById('viewFlowerModal'));
                modal.show();
            } else {
                FlowerUtils.showMessage('获取鲜花详情失败: ' + data.message, 'error');
            }
        } catch (error) {
            console.error('Error getting flower details:', error);
            FlowerUtils.showMessage('获取鲜花详情失败', 'error');
        }
    }

    populateViewModal(flower) {
        console.log('Populating view modal for flower:', flower.name);

        const image = document.getElementById('viewFlowerImage');
        if (image) image.src = flower.imageUrl || '/images/default-flower.jpg';

        document.getElementById('viewFlowerName').textContent = flower.name;
        document.getElementById('viewFlowerCategory').textContent = flower.categoryName || '未分类';
        document.getElementById('viewFlowerPrice').textContent = '¥' + parseFloat(flower.price).toFixed(2);
        document.getElementById('viewFlowerStock').textContent = flower.stock;
        document.getElementById('viewFlowerCreatedTime').textContent = FlowerUtils.formatDate(flower.createdTime);
        document.getElementById('viewFlowerDescription').textContent = flower.description || '暂无描述';

        const statusBadge = document.getElementById('viewFlowerStatus');
        if (statusBadge) {
            const statusText = this.getStatusText(flower.status);
            const statusClass = this.getStatusClass(flower.status);
            statusBadge.className = `status-badge ${statusClass}`;
            statusBadge.textContent = statusText;
        }
    }

    async toggleFlowerStatus(flowerId, flowerName, currentStatus) {
        const action = currentStatus === 'AVAILABLE' ? '下架' : '上架';
        const confirmMessage = `确定要${action}鲜花 "${flowerName}" 吗？`;

        if (!confirm(confirmMessage)) {
            return;
        }

        try {
            const response = await fetch(`/admin/flowers/${flowerId}/toggle-status`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                }
            });

            const data = await response.json();

            if (data.success) {
                FlowerUtils.showMessage(`鲜花已${action}成功`, 'success');
                this.loadStatistics();
                this.loadFlowers();
            } else {
                FlowerUtils.showMessage('操作失败: ' + data.message, 'error');
            }
        } catch (error) {
            console.error('Error toggling flower status:', error);
            FlowerUtils.showMessage('操作失败，请重试', 'error');
        }
    }

    async deleteFlower(flowerId, flowerName) {
        const confirmMessage = `确定要删除鲜花 "${flowerName}" 吗？此操作不可撤销！`;

        if (!confirm(confirmMessage)) {
            return;
        }

        try {
            const response = await fetch(`/admin/flowers/${flowerId}`, {
                method: 'DELETE'
            });

            const data = await response.json();

            if (data.success) {
                FlowerUtils.showMessage('鲜花删除成功', 'success');
                this.loadStatistics();
                this.loadFlowers();
            } else {
                FlowerUtils.showMessage('删除失败: ' + data.message, 'error');
            }
        } catch (error) {
            console.error('Error deleting flower:', error);
            FlowerUtils.showMessage('删除失败，请重试', 'error');
        }
    }

    applyFilters() {
        console.log('Applying filters');
        this.filters = {
            search: FlowerUtils.getValue('searchFilter'),
            category: FlowerUtils.getValue('categoryFilter'),
            status: FlowerUtils.getValue('statusFilter'),
            stock: FlowerUtils.getValue('stockFilter')
        };
        this.currentPage = 1;
        this.loadFlowers();
    }

    resetFilters() {
        console.log('Resetting filters');
        FlowerUtils.setValue('searchFilter', '');
        FlowerUtils.setValue('categoryFilter', '');
        FlowerUtils.setValue('statusFilter', '');
        FlowerUtils.setValue('stockFilter', '');
        this.applyFilters();
    }

    updatePagination(totalCount) {
        const pagination = document.getElementById('paginationContainer');
        if (!pagination) return;

        const totalPages = Math.ceil(totalCount / this.pageSize);
        if (totalPages <= 0) {
            pagination.innerHTML = '';
            return;
        }

        const startRecord = (this.currentPage - 1) * this.pageSize + 1;
        const endRecord = Math.min(this.currentPage * this.pageSize, totalCount);

        document.getElementById('startRecord').textContent = startRecord;
        document.getElementById('endRecord').textContent = endRecord;
        document.getElementById('totalRecords').textContent = totalCount;

        pagination.innerHTML = '';

        // 添加上一页按钮
        const prevLi = document.createElement('li');
        prevLi.className = `page-item ${this.currentPage === 1 ? 'disabled' : ''}`;
        const prevLink = document.createElement('a');
        prevLink.className = 'page-link';
        prevLink.href = '#';
        prevLink.dataset.page = this.currentPage - 1;
        prevLink.innerHTML = '<i class="fas fa-angle-left"></i>';
        prevLink.title = '上一页';
        prevLi.appendChild(prevLink);
        pagination.appendChild(prevLi);

        // 添加页码按钮
        const maxVisiblePages = 5;
        let startPage = Math.max(1, this.currentPage - Math.floor(maxVisiblePages / 2));
        let endPage = Math.min(totalPages, startPage + maxVisiblePages - 1);

        if (endPage - startPage < maxVisiblePages - 1) {
            startPage = Math.max(1, endPage - maxVisiblePages + 1);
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

        // 添加下一页按钮
        const nextLi = document.createElement('li');
        nextLi.className = `page-item ${this.currentPage === totalPages ? 'disabled' : ''}`;
        const nextLink = document.createElement('a');
        nextLink.className = 'page-link';
        nextLink.href = '#';
        nextLink.dataset.page = this.currentPage + 1;
        nextLink.innerHTML = '<i class="fas fa-angle-right"></i>';
        nextLink.title = '下一页';
        nextLi.appendChild(nextLink);
        pagination.appendChild(nextLi);
    }

    createPageLink(page, content, title = '', disabled = false, active = false) {
        const li = document.createElement('li');
        li.className = `page-item ${disabled ? 'disabled' : ''} ${active ? 'active' : ''}`;

        const a = document.createElement('a');
        a.className = 'page-link';
        a.href = '#';
        a.dataset.page = page;
        if (title) a.title = title;
        a.innerHTML = content;

        li.appendChild(a);
        return li;
    }

    getStatusBadge(status) {
        const statusMap = {
            'AVAILABLE': {class: 'status-available', text: '在售'},
            'DISCONTINUED': {class: 'status-discontinued', text: '下架'},
            'SOLD_OUT': {class: 'status-sold-out', text: '售罄'}
        };

        const statusInfo = statusMap[status] || {class: 'status-unknown', text: '未知'};
        return `<span class="status-badge ${statusInfo.class}">${statusInfo.text}</span>`;
    }

    getStatusClass(status) {
        const statusMap = {
            'AVAILABLE': 'status-available',
            'DISCONTINUED': 'status-discontinued',
            'SOLD_OUT': 'status-sold-out'
        };
        return statusMap[status] || 'status-unknown';
    }

    getStatusText(status) {
        const statusMap = {
            'AVAILABLE': '在售',
            'DISCONTINUED': '下架',
            'SOLD_OUT': '售罄'
        };
        return statusMap[status] || '未知';
    }
}

// 初始化
document.addEventListener('DOMContentLoaded', () => {
    console.log('DOM fully loaded and parsed');

    if (!flowerManagement) {
        console.log('Creating new FlowerManagement instance');
        flowerManagement = new FlowerManagement();

        // 给DOM一些时间完全加载
        setTimeout(() => {
            flowerManagement.init().catch(error => {
                console.error('Failed to initialize FlowerManagement:', error);
                // 即使初始化失败，也尝试加载默认数据
                try {
                    // 尝试加载默认分类
                    if (flowerManagement.categoryManager) {
                        flowerManagement.categoryManager.loadDefaultCategories();
                    }
                    // 尝试加载鲜花列表
                    flowerManagement.loadFlowers().catch(e => console.error('Failed to load flowers:', e));
                } catch (e) {
                    console.error('Recovery failed:', e);
                }

                FlowerUtils.showMessage('系统初始化失败，请刷新页面重试', 'error');
            });
        }, 500);
    } else {
        console.log('FlowerManagement already initialized');
    }
});