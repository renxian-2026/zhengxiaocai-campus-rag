package com.zhengxiaocai.common;

/**
 * 分页数据结构，字段与前端约定一致。
 */
public class PageData {

	/** 当前页记录 */
	private Object records;

	/** 总条数 */
	private long total;

	/** 页码 */
	private int page;

	/** 每页条数 */
	private int size;

	/**
	 * 构造分页数据。
	 *
	 * @param records 当前页记录
	 * @param total 总条数
	 * @param page 页码
	 * @param size 每页条数
	 */
	public PageData(Object records, long total, int page, int size) {
		this.records = records;
		this.total = total;
		this.page = page;
		this.size = size;
	}

	public Object getRecords() {
		return records;
	}

	public void setRecords(Object records) {
		this.records = records;
	}

	public long getTotal() {
		return total;
	}

	public void setTotal(long total) {
		this.total = total;
	}

	public int getPage() {
		return page;
	}

	public void setPage(int page) {
		this.page = page;
	}

	public int getSize() {
		return size;
	}

	public void setSize(int size) {
		this.size = size;
	}
}
